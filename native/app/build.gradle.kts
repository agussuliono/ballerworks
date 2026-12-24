plugins{alias(libs.plugins.android.application);alias(libs.plugins.kotlin.android);alias(libs.plugins.kotlin.compose)}
android{namespace="id.ballerworks.app";compileSdk=34
 defaultConfig{applicationId="id.ballerworks.native";minSdk=26;targetSdk=34;versionCode=250;versionName="1.0.16"}
 buildFeatures{compose=true}
 // Tanda tangan tetap dari secret CI supaya auto update tidak
 // ditolak Android. Tanpa secret build lokal tetap debug bawaan.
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
  if(!berkasKunci.isNullOrBlank())
   signingConfig=signingConfigs.getByName("tetap")
  proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"),
   "proguard-rules.pro")}}
 compileOptions{sourceCompatibility=JavaVersion.VERSION_17;targetCompatibility=JavaVersion.VERSION_17}
 kotlinOptions{jvmTarget="17"}
 testOptions{unitTests{all{it.useJUnitPlatform()}}}}
dependencies{
 implementation(project(":core-domain"));implementation(project(":core-data"))
 implementation(project(":core-designsystem"));implementation(project(":feature-laporan"));implementation(project(":feature-gridfoto"))
 implementation(platform(libs.compose.bom));implementation(libs.compose.ui);implementation(libs.compose.material3);implementation(libs.activity.compose);testImplementation(libs.junit.jupiter)}
