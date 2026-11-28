$repoRoot = "C:\Users\Harsha vardhan\Downloads\vanguard-mutual-insurance\vanguard-mutual-insurance"
$mavenHome = "$repoRoot\.mvn-bin\apache-maven-3.9.9"
$classworldsJar = "$mavenHome\boot\plexus-classworlds-2.8.0.jar"
$m2Conf = "$mavenHome\bin\m2.conf"
$javaExe = "C:\Program Files\Java\jdk-25.0.3\bin\java.exe"

& $javaExe `
    "-Dclassworlds.conf=$m2Conf" `
    "-Dmaven.home=$mavenHome" `
    "-Dmaven.multiModuleProjectDirectory=$PWD" `
    -classpath $classworldsJar `
    org.codehaus.plexus.classworlds.launcher.Launcher $args
