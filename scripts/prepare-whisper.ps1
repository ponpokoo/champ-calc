# Run once before building the optional Whisper debug APK (PowerShell + tar).
$ErrorActionPreference = 'Stop'
$root = Join-Path $PSScriptRoot '..'
$cache = Join-Path $root 'build/whisper'
$dest = Join-Path $root '.whisper'
$assets = Join-Path $dest 'assets'
New-Item -ItemType Directory -Force -Path $cache,$assets | Out-Null
$version = (Select-String -Path (Join-Path $root 'gradle/libs.versions.toml') -Pattern '^sherpaOnnx = "([^"]+)"').Matches[0].Groups[1].Value
function Get-WhisperArtifact($file, $url, $sha) {
    $path = Join-Path $cache $file
    if (!(Test-Path $path) -or (Get-FileHash $path).Hash -ne $sha) {
        curl.exe -fLsS --retry 2 "https://github.com/k2-fsa/sherpa-onnx/releases/download/$url" -o $path
        if ($LASTEXITCODE -ne 0) { throw "Download failed for $file" }
    }
    if ((Get-FileHash $path).Hash -ne $sha) { throw "Checksum mismatch for $file" }
    return $path
}
$aar = Get-WhisperArtifact 'sherpa.aar' "v$version/sherpa-onnx-static-link-onnxruntime-$version.aar" 'a051bbb75282302f9b2703001232a4a24a8badd5d42ce2e387fd5fcacb1f7960'
$model = Get-WhisperArtifact 'tiny.tar.bz2' 'asr-models/sherpa-onnx-whisper-tiny.tar.bz2' 'c46116994e539aa165266d96b325252728429c12535eb9d8b6a2b10f129e66b1'
tar -xf $model -C $assets sherpa-onnx-whisper-tiny/tiny-encoder.int8.onnx sherpa-onnx-whisper-tiny/tiny-decoder.int8.onnx sherpa-onnx-whisper-tiny/tiny-tokens.txt
if ($LASTEXITCODE -ne 0) { throw 'Whisper model extraction failed' }
Copy-Item -LiteralPath $aar -Destination (Join-Path $dest "sherpa-$version.aar")
Write-Output 'Whisper Tiny is ready for assembleDebug.'
