"""Smoke exact shipped QA APK using Android's actual permission UI and MediaStore."""
import pathlib, re, subprocess, time, xml.etree.ElementTree as ET, zlib, struct, json, traceback
OUT=pathlib.Path("api30-diagnosis"); OUT.mkdir(exist_ok=True)
PKG="id.ballerworks.native.qa.polish.preview"
def adb(*args, check=True):
    return subprocess.run(["adb",*args],check=check,stdout=subprocess.PIPE,stderr=subprocess.STDOUT).stdout
def shell(*args,check=True):
    return adb("shell",*args,check=check).decode(errors="replace")
def snap(name):
    (OUT/(name+".png")).write_bytes(adb("exec-out","screencap","-p"))
def tree():
    shell("uiautomator","dump","/sdcard/bw-window.xml", check=False)
    data=adb("exec-out","cat","/sdcard/bw-window.xml",check=False)
    (OUT/"latest-window.xml").write_bytes(data)
    try:return ET.fromstring(data)
    except ET.ParseError:return None
def find(predicate, label, seconds=40):
    end=time.monotonic()+seconds
    while time.monotonic()<end:
        crash=adb("logcat","-d","-b","crash").decode(errors="replace")
        if "Process: "+PKG in crash:
            snap("app-crashed")
            raise AssertionError(crash)
        root=tree()
        if root is not None:
            for node in root.iter("node"):
                if predicate(node.attrib):
                    return node.attrib
        time.sleep(1)
    snap("missing-"+re.sub(r"[^a-zA-Z0-9]+","-",label))
    raise AssertionError("UI missing: "+label)
def tap(a):
    x1,y1,x2,y2=map(int,re.findall(r"\d+",a["bounds"]))
    shell("input","tap",str((x1+x2)//2),str((y1+y2)//2))
def text_is(value):
    return lambda a:a.get("text")==value or a.get("content-desc")==value
def start_home():
    shell("am","start","-W","-n",PKG+"/id.ballerworks.app.MainActivity")
    find(lambda a:"BallerWorks — sentuh untuk membuka menu" in a.get("content-desc","") or a.get("text")=="BallerWorks","home")
def open_menu(label):
    tap(find(lambda a:"BallerWorks — sentuh untuk membuka menu" in a.get("content-desc","") or a.get("text")=="BallerWorks","home-menu"))
    tap(find(lambda a:label+" — buka "+label in a.get("content-desc","") or a.get("text")==label,"menu-"+label))
def menu():
    start_home()
    open_menu("Grid Foto")
def checked_theme(root,theme):
    # Compose exports the radio state on the parent and the human-readable
    # label on a descendant. Assert one and only one checked theme radio.
    if root is None:return False
    names={"Tema Gelap","Tema Terang","Tema Sesuai Sistem"}
    states={}
    for node in root.iter("node"):
        if node.get("checkable")!="true":continue
        labels={child.get("content-desc") for child in node.iter("node")}&names
        if len(labels)==1:
            states[labels.pop()]=node.get("checked")=="true" or node.get("selected")=="true"
    return set(states)==names and [k for k,v in states.items() if v]==["Tema "+theme]
def wait_checked_theme(theme):
    end=time.monotonic()+35
    while time.monotonic()<end:
        assert_alive()
        if checked_theme(tree(),theme):return
        time.sleep(1)
    snap("missing-theme-selected")
    raise AssertionError("Expected exactly one checked theme: "+theme)
def workspace_smoke():
    start_home()
    tap(find(lambda a:"Case Sisa Awal:" in a.get("content-desc",""),"sisa-case"))
    tap(find(text_is("Angka 7"),"key-7"))
    find(lambda a:"Case Sisa Awal: 7" in a.get("content-desc",""),"value-7")
    snap("00a-numpad")
    tap(find(text_is("Tutup numpad"),"close-numpad"))
    tap(find(text_is("Lihat Rincian"),"open-report"))
    find(text_is("Rincian Laporan"),"report")
    snap("00b-report")
    tap(find(text_is("Tutup Rincian"),"close-report"))
    open_menu("Pengaturan")
    find(text_is("Pengaturan"),"settings")
    theme="Gelap" if int(shell("getprop","ro.build.version.sdk").strip())<34 else "Terang"
    tap(find(text_is("Tema "+theme),"theme-"+theme))
    wait_checked_theme(theme)
    (OUT/("00c-settings-"+theme.lower()+".xml")).write_bytes((OUT/"latest-window.xml").read_bytes())
    snap("00c-settings-"+theme.lower())
    tap(find(text_is("Kembali dari Pengaturan"),"settings-back"))
    assert_alive()
    print("PASS: actual home input, numpad, report, settings and "+theme)
def assert_alive():
    assert shell("pidof",PKG,check=False).strip(),"App not running"
    crash=adb("logcat","-d","-b","crash").decode(errors="replace")
    assert "Process: "+PKG not in crash,crash
def png(path,r,g,b):
    def chunk(t,v):return struct.pack(">I",len(v))+t+v+struct.pack(">I",zlib.crc32(t+v)&0xffffffff)
    data=zlib.compress((b"\0"+bytes([r,g,b])*200)*160)
    path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",200,160,8,2,0,0,0))+chunk(b"IDAT",data)+chunk(b"IEND",b""))

ROOT=OUT
CANDIDATE="id.ballerworks.native.qa.polish.preview"
BASELINE="id.ballerworks.native.qa.ceramic.preview"
MEDIA_URI="content://media/external/images/media"
results={}
def set_case(name,pkg,first=False):
    global OUT,PKG
    OUT=ROOT/name; OUT.mkdir(exist_ok=True);PKG=pkg
    shell("am","force-stop",PKG)
    shell("pm","clear",PKG)
    if not first:
        # Reset only synthetic emulator QA app permission state; never touch user device.
        shell("pm","revoke",PKG,"android.permission.READ_EXTERNAL_STORAGE",check=False)
        shell("pm","clear-permission-flags",PKG,"android.permission.READ_EXTERNAL_STORAGE","user-set","user-fixed",check=False)
    adb("logcat","-c")
def evidence(stage):
    path=OUT/(stage+".txt")
    cmds=[
      ("package",["dumpsys","package",PKG]),
      ("appops",["cmd","appops","get",PKG]),
      ("shell-media",["content","query","--uri",MEDIA_URI,"--projection","_id:_display_name:is_pending:owner_package_name"]),
      ("shell-media-fallback",["content","query","--uri",MEDIA_URI,"--projection","_id:_display_name:is_pending"]),
      ("app-uid-media-best-effort",["run-as",PKG,"content","query","--uri",MEDIA_URI,"--projection","_id:_display_name:is_pending"]),
      ("app-uid-query-mime-best-effort",["run-as",PKG,"content","query","--uri",MEDIA_URI,"--projection","_id:_display_name"]),
      ("running",["pidof",PKG]),
    ]
    with path.open("w") as f:
      for label,cmd in cmds:
        f.write("\n--- "+label+" ---\n"+shell(*cmd,check=False)+"\n")
    try:tree()
    except Exception:pass
    if (OUT/"latest-window.xml").exists():
        (OUT/(stage+".xml")).write_bytes((OUT/"latest-window.xml").read_bytes())
    snap(stage)
def deny_first():
    menu()
    deny=find(lambda a:a.get("resource-id","").endswith(":id/permission_deny_button"),"permission-deny")
    tap(deny)
    find(text_is("Pilih foto dengan aman"),"denied")
    evidence("01-denied")
def allow_ui_after_denial():
    tap(find(text_is("Izinkan Galeri"),"allow-gallery"))
    allow=find(lambda a:a.get("resource-id","").endswith(":id/permission_allow_button") or a.get("text")=="Allow","permission-allow")
    tap(allow)
def allow_pm():
    shell("am","force-stop",PKG)
    shell("pm","grant",PKG,"android.permission.READ_EXTERNAL_STORAGE")
    menu()
def seed():
    shell("am","force-stop",PKG)
    # Use a separate test-only MediaStore owner to write and explicitly publish
    # six real images. adb push + MEDIA_SCANNER_SCAN_FILE left them pending on API30.
    output=shell("am","instrument","-w","id.ballerworks.qa.mediafixture/.SeedInstrumentation")
    (ROOT/"seed-instrumentation.txt").write_text(output)
    assert "Published six synthetic MediaStore images" in output and "INSTRUMENTATION_CODE: -1" in output,output
    end=time.monotonic()+45
    while time.monotonic()<end:
        media=shell("content","query","--uri",MEDIA_URI,"--projection","_id:_display_name:is_pending",check=False)
        (ROOT/"seed-index.txt").write_text(media)
        rows=re.findall(r"_display_name=(seed-[0-5]\.png), is_pending=(\d+)",media)
        if sorted(rows)==[(f"seed-{i}.png","0") for i in range(6)]:break
        time.sleep(2)
    else:raise AssertionError("MediaStore did not publish exactly six seeds")
    menu()
def inspect_loaded():
    # Record zero vs six without masking crash or replacing native gallery.
    try:
        find(text_is("Foto 1"),"first-photo",seconds=18)
        evidence("04-loaded")
        tap(find(text_is("Foto 1"),"photo-1"))
        tap(find(text_is("Foto 2"),"photo-2"))
        find(lambda a:"Selesai memilih 2 foto" in a.get("content-desc",""),"two-selected")
        evidence("05-selected")
        tap(find(lambda a:"Selesai memilih" in a.get("content-desc","") or a.get("text")=="Selesai","done"))
        first=find(lambda a:a.get("text")=="Mengerti" or "Foto 1 dari 2" in a.get("content-desc",""),"editor-or-tutorial")
        if first.get("text")=="Mengerti":tap(first)
        find(lambda a:"Foto 1 dari 2" in a.get("content-desc",""),"editor-photo")
        evidence("06-editor")
        shell("input","keyevent","4")
        find(text_is("Pilih Foto"),"back-to-gallery")
        assert_alive()
        evidence("07-back")
        return "LOADED_EDITOR_PASS"
    except AssertionError as e:
        evidence("04-fail")
        return str(e)
def select_dark():
    start_home()
    open_menu("Pengaturan")
    tap(find(text_is("Tema Gelap"),"theme-dark"))
    wait_checked_theme("Gelap")
    tap(find(text_is("Kembali dari Pengaturan"),"settings-back"))
def one(name,pkg,method,first=False):
    set_case(name,pkg,first)
    try:
        if first:workspace_smoke()
        else:select_dark()
        deny_first()
        if method=="pm":allow_pm()
        else:allow_ui_after_denial()
        find(text_is("Pilih Foto"),"gallery-title")
        if first:
            find(text_is("Belum ada foto"),"initial-empty")
            evidence("02-initial-empty")
            seed()
        # Same seeded store for both package identities and both permission paths.
        evidence("03-before-grid")
        results[name]=inspect_loaded()
    except Exception as e:
        results[name]="HARNESS_OR_APP_ERROR:"+str(e)
        (OUT/"exception.txt").write_text(traceback.format_exc())
        try:evidence("case-error")
        except Exception:pass
    finally:
        (OUT/"crash.txt").write_bytes(adb("logcat","-d","-b","crash",check=False))
        (OUT/"logcat.txt").write_bytes(adb("logcat","-d","-t","3000",check=False))
        (ROOT/"results.json").write_text(json.dumps(results,indent=2))
        shell("am","force-stop",PKG)
def main():
    assert shell("getprop","ro.build.version.sdk").strip()=="30"
    # Reproduce failing input/permission sequence before adding any media.
    one("candidate-dark-pm-after-empty",CANDIDATE,"pm",first=True)
    # Compare package visibility with same published images, without clearing storage.
    one("baseline-pm-existing",BASELINE,"pm")
    one("candidate-pm-existing",CANDIDATE,"pm")
    # Real UI denial/regrant rather than shell forcing permission.
    one("candidate-ui-existing",CANDIDATE,"ui")
    one("baseline-ui-existing",BASELINE,"ui")
    print(json.dumps(results,indent=2))
    assert len(results)==5
    assert all(v=="LOADED_EDITOR_PASS" for v in results.values()),results
main()
