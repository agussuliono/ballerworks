plugins{alias(libs.plugins.android.application);alias(libs.plugins.kotlin.android);alias(libs.plugins.kotlin.compose)}
android{namespace="id.ballerworks.app";compileSdk=34
 defaultConfig{applicationId="id.ballerworks.native";minSdk=26;targetSdk=34;versionCode=10;versionName="0.10-native"}
 buildFeatures{compose=true}
 // Ukuran kecil: R8 + shrink resources juga di debug.
 buildTypes{debug{isMinifyEnabled=true;isShrinkResources=true
  proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"),
   "proguard-rules.pro")}}
 compileOptions{sourceCompatibility=JavaVersion.VERSION_17;targetCompatibility=JavaVersion.VERSION_17}
 kotlinOptions{jvmTarget="17"}}
dependencies{
 implementation(project(":core-domain"));implementation(project(":core-data"))
 implementation(project(":core-designsystem"));implementation(project(":feature-laporan"));implementation(project(":feature-gridfoto"))
 implementation(platform(libs.compose.bom));implementation(libs.compose.ui);implementation(libs.compose.material3);implementation(libs.activity.compose)}
