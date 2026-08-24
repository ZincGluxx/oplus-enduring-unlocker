# 长续航增强 LSPosed 模块 - 免 Gradle 构建脚本
$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$app  = Join-Path $root "app"
$out  = Join-Path $root "build"
$src  = Join-Path $app "src\main"

$sdk  = "$env:LOCALAPPDATA\Android\Sdk"
$bt   = Join-Path $sdk "build-tools\36.0.0"
$plat = Join-Path $sdk "platforms\android-36\android.jar"

Remove-Item -Recurse -Force $out -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path "$out\stub_classes","$out\classes","$out\dex","$out\gen" | Out-Null

Write-Host "[1/8] compiling xposed stubs..."
$stubSrc = Get-ChildItem -Recurse -Filter *.java (Join-Path $src "stubs") | ForEach-Object { $_.FullName }
$env:CLASSPATH = $plat
& javac -nowarn -d "$out\stub_classes" @stubSrc
$code = $LASTEXITCODE
Remove-Item Env:CLASSPATH
if ($code -ne 0) { throw "stub javac failed" }
& jar cf "$out\xposed-stub.jar" -C "$out\stub_classes" .

Write-Host "[2/8] compiling resources..."
& (Join-Path $bt "aapt2.exe") compile --dir (Join-Path $src "res") -o "$out\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Host "[3/8] linking resources + manifest..."
& (Join-Path $bt "aapt2.exe") link -I $plat `
    --manifest (Join-Path $src "AndroidManifest.xml") `
    -A (Join-Path $src "assets") `
    "$out\res.zip" `
    --min-sdk-version 29 --target-sdk-version 34 `
    --java "$out\gen" `
    -o "$out\base.apk" --auto-add-overlay
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Host "[4/8] compiling sources..."
$genSrc     = Get-ChildItem -Recurse -Filter *.java "$out\gen"      | ForEach-Object { $_.FullName }
$appSources = Get-ChildItem -Recurse -Filter *.java (Join-Path $src "java") | ForEach-Object { $_.FullName }
$env:CLASSPATH = "$plat;$out\xposed-stub.jar"
& javac -nowarn -source 17 -target 17 -d "$out\classes" (@($genSrc) + @($appSources))
$code = $LASTEXITCODE
Remove-Item Env:CLASSPATH
if ($code -ne 0) { throw "javac failed" }

Write-Host "[5/8] dexing..."
& (Join-Path $bt "d8.bat") --release --lib $plat --min-api 29 --output "$out\dex" (Get-ChildItem -Recurse "$out\classes\*.class" | ForEach-Object { $_.FullName })
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Host "[6/8] injecting classes.dex..."
python (Join-Path $root "pack.py") "$out\base.apk" "$out\dex\classes.dex"

Write-Host "[7/8] zipalign..."
& (Join-Path $bt "zipalign.exe") -f 4 "$out\base.apk" "$out\aligned.apk"

Write-Host "[8/8] signing..."
$ks = "$env:USERPROFILE\.android\debug.keystore"
if (-not (Test-Path $ks)) {
    New-Item -ItemType Directory -Force -Path (Split-Path $ks) | Out-Null
    & keytool -genkeypair -v -keystore $ks -storepass android -keypass android `
        -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 `
        -dname "CN=Android Debug,O=Android,C=US"
}
$finalApk = Join-Path $root "EnduringUnlock-v3.1.apk"
& (Join-Path $bt "apksigner.bat") sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --out $finalApk "$out\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

Write-Host "`nDONE -> $finalApk" -ForegroundColor Green
