plugins{alias(libs.plugins.android.library);alias(libs.plugins.kotlin.android);alias(libs.plugins.kotlin.compose)}
android{namespace="id.ballerworks.featurelaporan";compileSdk=34;defaultConfig{minSdk=26}
 compileOptions{sourceCompatibility=JavaVersion.VERSION_17;targetCompatibility=JavaVersion.VERSION_17}
 kotlinOptions{jvmTarget="17"};buildFeatures{compose=true}
 testOptions{unitTests{all{it.useJUnitPlatform()}}}}
dependencies{implementation(project(":core-domain"));implementation(project(":core-data"));implementation(project(":core-designsystem"));implementation(platform(libs.compose.bom));implementation(libs.compose.ui);implementation(libs.compose.material3);implementation(libs.activity.compose);implementation(libs.coroutines.android);testImplementation(libs.junit.jupiter)}
