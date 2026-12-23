$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
$env:JAVA_HOME="C:\Program Files\Android\openjdk\jdk-21.0.13.1"
$env:Path="$env:JAVA_HOME\bin;C:\Program Files (x86)\Android\android-sdk\build-tools\37.0.0;$env:Path"
$jar="C:\Program Files (x86)\Android\android-sdk\platforms\android-36\android.jar"
function Assert-Result {if($LASTEXITCODE -ne 0){throw "Error $LASTEXITCODE"}}
New-Item -ItemType Directory -Force build,build\classes | Out-Null
aapt2 compile --dir res -o build\res.zip
Assert-Result
aapt2 link -o build\base.apk -I $jar --manifest AndroidManifest.xml build\res.zip
Assert-Result
javac --release 11 -encoding UTF-8 -classpath $jar -d build\classes Main.java Log.java
Assert-Result
jar cf build\code.jar -C build\classes .
Assert-Result
d8.bat --min-api 29 --lib $jar --output build build\code.jar
Assert-Result
jar uf build\base.apk -C build classes.dex
Assert-Result
zipalign -f 4 build\base.apk build\aligned.apk
Assert-Result
$key=Join-Path $env:LOCALAPPDATA 'VistaClaseFirma'
New-Item -ItemType Directory -Force $key | Out-Null
if(!(Test-Path "$key\firma.p12")){
 $env:VISTAPASS=[guid]::NewGuid().ToString("N")
 ConvertTo-SecureString $env:VISTAPASS -AsPlainText -Force | ConvertFrom-SecureString | Set-Content "$key\clave"
 keytool -genkeypair -alias vista -keystore "$key\firma.p12" -storepass:env VISTAPASS -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Vista Clase"
 Assert-Result
}else{$env:VISTAPASS=[Net.NetworkCredential]::new('',(Get-Content "$key\clave" | ConvertTo-SecureString)).Password}
try{
 apksigner.bat sign --ks "$key\firma.p12" --ks-pass env:VISTAPASS --out VistaClase.apk build\aligned.apk
 Assert-Result
}finally{Remove-Item Env:VISTAPASS}
apksigner.bat verify --verbose VistaClase.apk
Assert-Result
aapt2 dump badging VistaClase.apk | Select-Object -First 10
