# Disposable synthetic certificates for Android instrumentation. Never use on a rover.
$openssl = 'C:\Program Files\Git\usr\bin\openssl.exe'
$scratch = Join-Path $PSScriptRoot '..\app\build\phase335-tls'
$target = Join-Path $PSScriptRoot '..\app\src\androidTest\assets\phase335'
New-Item -ItemType Directory -Force -Path $scratch, $target | Out-Null
& $openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -noenc -days 3650 -subj '/CN=Mama GCS synthetic test CA' -addext 'basicConstraints=critical,CA:TRUE' -addext 'keyUsage=critical,keyCertSign,cRLSign' -keyout (Join-Path $scratch 'ca.key') -out (Join-Path $target 'ca.crt')
if ($LASTEXITCODE -ne 0) { throw 'Synthetic CA generation failed' }
& $openssl req -new -newkey ec -pkeyopt ec_paramgen_curve:P-256 -noenc -subj '/CN=localhost' -keyout (Join-Path $target 'server.key') -out (Join-Path $scratch 'server.csr')
if ($LASTEXITCODE -ne 0) { throw 'Synthetic server key generation failed' }
Set-Content -LiteralPath (Join-Path $scratch 'server.ext') -Value @('basicConstraints=critical,CA:FALSE','keyUsage=critical,digitalSignature','extendedKeyUsage=serverAuth','subjectAltName=IP:127.0.0.1,DNS:localhost')
& $openssl x509 -req -in (Join-Path $scratch 'server.csr') -CA (Join-Path $target 'ca.crt') -CAkey (Join-Path $scratch 'ca.key') -CAserial (Join-Path $scratch 'ca.srl') -CAcreateserial -days 3650 -extfile (Join-Path $scratch 'server.ext') -out (Join-Path $target 'server.crt')
if ($LASTEXITCODE -ne 0) { throw 'Synthetic server certificate generation failed' }
& $openssl req -new -newkey ec -pkeyopt ec_paramgen_curve:P-256 -noenc -subj '/CN=Mama GCS synthetic client' -keyout (Join-Path $target 'client.key') -out (Join-Path $scratch 'client.csr')
if ($LASTEXITCODE -ne 0) { throw 'Synthetic client key generation failed' }
Set-Content -LiteralPath (Join-Path $scratch 'client.ext') -Value @('basicConstraints=critical,CA:FALSE','keyUsage=critical,digitalSignature','extendedKeyUsage=clientAuth')
& $openssl x509 -req -in (Join-Path $scratch 'client.csr') -CA (Join-Path $target 'ca.crt') -CAkey (Join-Path $scratch 'ca.key') -CAserial (Join-Path $scratch 'ca.srl') -days 3650 -extfile (Join-Path $scratch 'client.ext') -out (Join-Path $target 'client.crt')
if ($LASTEXITCODE -ne 0) { throw 'Synthetic client certificate generation failed' }
& $openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -noenc -days 3650 -subj '/CN=Wrong synthetic test CA' -addext 'basicConstraints=critical,CA:TRUE' -addext 'keyUsage=critical,keyCertSign,cRLSign' -keyout (Join-Path $scratch 'other-ca.key') -out (Join-Path $target 'other-ca.crt')
if ($LASTEXITCODE -ne 0) { throw 'Synthetic wrong CA generation failed' }
Write-Output 'Synthetic test-only CA, server and client files generated.'
