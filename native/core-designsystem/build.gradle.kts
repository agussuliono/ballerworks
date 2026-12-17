plugins{alias(libs.plugins.android.library);alias(libs.plugins.kotlin.android);alias(libs.plugins.kotlin.compose)}
android{namespace="id.ballerworks.coredesignsystem";compileSdk=34;defaultConfig{minSdk=26}
 compileOptions{sourceCompatibility=JavaVersion.VERSION_17;targetCompatibility=JavaVersion.VERSION_17}
 kotlinOptions{jvmTarget="17"};buildFeatures{compose=true}
 testOptions{unitTests{all{it.useJUnitPlatform()}}}}
dependencies{implementation(platform(libs.compose.bom));implementation(libs.compose.ui);implementation(libs.compose.material3);testImplementation(libs.junit.jupiter)}
