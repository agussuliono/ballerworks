"""End-to-end gallery stress test: test-owner media, bounded emulated RAM, actual app UI."""
import importlib.util, pathlib, re, time, json, os, subprocess
spec=importlib.util.spec_from_file_location("device",pathlib.Path(__file__).with_name("device-grid-smoke.py"))
d=importlib.util.module_from_spec(spec);spec.loader.exec_module(d)
d.OUT=pathlib.Path("gallery-stress-out");d.OUT.mkdir(exist_ok=True)
d.PKG=os.environ.get("BW_QA_PACKAGE",d.PKG)
OUT=d.OUT
COUNT=360
def write(name,value): (OUT/name).write_text(value)
def visible(root=None):
    root=d.tree() if root is None else root
    if root is None:return {}
    nodes={}
    for node in root.iter("node"):
        desc=node.get("content-desc","")
        m=re.match(r"^Foto (\d+)(?:,|$)",desc)
        if m: nodes[int(m.group(1))]=node.attrib
    return nodes
def publish():
    log=d.shell("am","instrument","-w","-r","-e","count","360","id.ballerworks.qa.mediafixture/.SeedInstrumentation")
    write("seed.txt",log)
    assert "Published 360 synthetic MediaStore images" in log and "INSTRUMENTATION_CODE: -1" in log,log
    expected=[(f"stress-{i:03}.png","0","id.ballerworks.qa.mediafixture") for i in range(COUNT)]
    end=time.monotonic()+60
    while time.monotonic()<end:
        media=d.shell("content","query","--uri","content://media/external/images/media","--projection","_id:_display_name:is_pending:owner_package_name",check=False)
        write("media.txt",media)
        rows=re.findall(r"_display_name=(stress-\d{3}\.png), is_pending=(\d+), owner_package_name=([^\s,]+)",media)
        if sorted(rows)==expected:return
        time.sleep(2)
    raise AssertionError("360 published rows not present")
def gallery_open():
    d.menu()
    # Fresh install: use only actual permission UI (both API 30 and 34).
    allow=d.find(lambda a:a.get("resource-id","").endswith((":id/permission_allow_button",":id/permission_allow_all_button"))
       or a.get("text") in {"Allow","Allow all"},"grant-full")
    d.tap(allow);d.find(d.text_is("Foto 1"),"first-photo")
def swipes_until(target):
    history=[]
    s=d.shell("wm","size")
    m=re.search(r"(\d+)x(\d+)",s);w,h=map(int,m.groups())
    for _ in range(48):
        d.assert_alive()
        v=visible();history.append(sorted(v))
        write(f"visible-to-{target}.json",json.dumps(history))
        if v and max(v)>=target:return v
        d.shell("input","swipe",str(w//2),str(int(h*.72)),str(w//2),str(int(h*.25)),"230")
        time.sleep(.15)
    raise AssertionError(f"Paging never reached {target}; last visible indices {sorted(v)}")
def selected_count(n):
    d.find(lambda a:f"Selesai memilih {n} foto" in a.get("content-desc",""),f"selected-{n}")
def mem(name):write(name,d.shell("dumpsys","meminfo",d.PKG,check=False))
def main():
    d.adb("logcat","-c")
    write("environment.txt",d.shell("getprop","ro.build.version.sdk")+d.shell("cat","/proc/meminfo")+d.shell("getprop","dalvik.vm.heapsize")+d.shell("getprop","dalvik.vm.heapgrowthlimit"))
    publish()
    d.shell("pm","clear",d.PKG)
    # Actual OS animation setting enabled for scroll and menu motion evidence.
    for k in ("animator_duration_scale","transition_animation_scale","window_animation_scale"):
        d.shell("settings","put","global",k,"1")
    gallery_open()
    d.snap("01-first-page");mem("mem-first.txt")
    d.tap(d.find(d.text_is("Foto 1"),"photo-1"));selected_count(1)
    d.shell("dumpsys","gfxinfo",d.PKG,"reset",check=False)
    v=swipes_until(121);d.snap("02-page-two");mem("mem-page2.txt")
    d.tap(v[max(v)]);selected_count(2)
    v=swipes_until(241);d.snap("03-page-three");mem("mem-page3.txt")
    d.tap(v[max(v)]);selected_count(3)
    v=swipes_until(360);d.snap("04-last-page");mem("mem-last.txt")
    # Exercise memory trim only on CI emulator, preserving actual selection.
    pid=d.shell("pidof",d.PKG).strip()
    result=subprocess.run(["adb","shell","am","send-trim-memory",d.PKG,"RUNNING_LOW"],capture_output=True,text=True)
    write("trim.txt",f"exit={result.returncode}\n{result.stdout}{result.stderr}")
    assert result.returncode==0 and "Error" not in result.stdout+result.stderr,"Trim request was not accepted"
    d.assert_alive();assert d.shell("pidof",d.PKG).strip()==pid
    selected_count(3);mem("mem-after-trim.txt")
    write("gfx-scroll.txt",d.shell("dumpsys","gfxinfo",d.PKG,"framestats",check=False))
    # Return to an actual folder and switch sort, preserving selection.
    d.tap(d.find(d.text_is("Pilih folder"),"folder"))
    target=d.find(lambda a:"Folder BWQA-A, 120 foto" in a.get("content-desc",""),"folder-A")
    d.snap("05-folder");d.tap(target);d.find(lambda a:re.match(r"^Foto 1(?:,|$)",a.get("content-desc","")) is not None,"folder-first")
    selected_count(3)
    d.tap(d.find(d.text_is("Urutkan foto"),"sort"))
    d.tap(d.find(d.text_is("Urutan Nama A–Z"),"sort-name"))
    d.find(lambda a:re.match(r"^Foto 1(?:,|$)",a.get("content-desc","")) is not None,"sorted-first")
    selected_count(3);d.snap("06-sorted")
    d.tap(d.find(lambda a:"Selesai memilih 3 foto" in a.get("content-desc",""),"done"))
    first=d.find(lambda a:a.get("text")=="Mengerti" or "Foto 1 dari 3" in a.get("content-desc",""),"editor-or-tutorial")
    if first.get("text")=="Mengerti":d.tap(first)
    d.find(lambda a:"Foto 1 dari 3" in a.get("content-desc",""),"editor")
    d.assert_alive();d.snap("07-editor");mem("mem-editor.txt")
    d.shell("input","keyevent","4");d.find(d.text_is("Pilih Foto"),"back");selected_count(3)
    d.assert_alive();d.snap("08-back")
    print("PASS: 360 media rows, three pages, folder/sort, trim, selection/editor/back")
try:main()
finally:
    (OUT/"crash.txt").write_bytes(d.adb("logcat","-d","-b","crash",check=False))
    (OUT/"logcat.txt").write_bytes(d.adb("logcat","-d","-t","3000",check=False))
