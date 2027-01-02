plugins{alias(libs.plugins.android.application);alias(libs.plugins.kotlin.android);alias(libs.plugins.kotlin.compose)}
// Dedicated QA identity is opt-in; it never replaces the stable or legacy preview package.
val qaPreview=providers.gradleProperty("ballerworksQa").orNull=="true"
android{namespace="id.ballerworks.app";compileSdk=34
 defaultConfig{applicationId="id.ballerworks.native";minSdk=26;targetSdk=34;versionCode=300;versionName="1.0.30";manifestPlaceholders["appLabel"]="BallerWorks";resValue("string","pintasan_target_package","id.ballerworks.native")}
 buildFeatures{compose=true}
 // Kunci produksi hanya untuk release, tidak pernah untuk debug.
 // Preview dipasang berdampingan dengan versi terpasang.
 val preview=providers.gradleProperty("ballerworksPreview").orNull=="true"
 val berkasKunci=System.getenv("BALLERWORKS_KEYSTORE_FILE")
 signingConfigs{
  if(!berkasKunci.isNullOrBlank())create("tetap"){
   storeFile=file(berkasKunci);storeType="PKCS12"
   storePassword=System.getenv("BALLERWORKS_KEYSTORE_PASSWORD")
   keyAlias=System.getenv("BALLERWORKS_KEY_ALIAS")
   keyPassword=System.getenv("BALLERWORKS_KEY_PASSWORD")}}
 // Ukuran kecil: R8 + shrink resources juga di debug.
 buildTypes{release{isMinifyEnabled=true;isShrinkResources=true;isDebuggable=false
  if(!berkasKunci.isNullOrBlank())signingConfig=signingConfigs.getByName("tetap")
  proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"),"proguard-rules.pro")}
 debug{isMinifyEnabled=true;isShrinkResources=true
  if(preview||qaPreview){
   // Preview untuk QA cepat. Release tetap dioptimasi R8.
   isMinifyEnabled=false;isShrinkResources=false
   applicationIdSuffix=if(qaPreview)".qa.precision.preview" else ".preview";versionNameSuffix="-preview"
   manifestPlaceholders["appLabel"]=if(qaPreview)"BallerWorks Precision QA" else "BallerWorks Sky Glass Preview"
   resValue("string","pintasan_target_package",
    if(qaPreview)"id.ballerworks.native.qa.precision.preview" else "id.ballerworks.native.preview")
  }
  proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"),
   "proguard-rules.pro")}}
 compileOptions{sourceCompatibility=JavaVersion.VERSION_17;targetCompatibility=JavaVersion.VERSION_17}
 kotlinOptions{jvmTarget="17"}
 testOptions{unitTests{all{it.useJUnitPlatform()}}}}
// Change only the QA debug output; release identity and version remain intact.
androidComponents{
 onVariants(selector().withBuildType("debug")){variant->
  if(qaPreview)variant.outputs.forEach{output->
   output.versionCode.set(312)
   output.versionName.set("1.0.42-preview")
  }
 }
}
dependencies{
 implementation(project(":core-domain"));implementation(project(":core-data"))
 implementation(project(":core-designsystem"));implementation(project(":feature-laporan"));implementation(project(":feature-gridfoto"))
 implementation(platform(libs.compose.bom));implementation(libs.compose.ui);implementation(libs.compose.material3);implementation(libs.activity.compose);testImplementation(libs.junit.jupiter)}
