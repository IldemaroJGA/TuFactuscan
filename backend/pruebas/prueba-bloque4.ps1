# =====================================================================
# TuFactuScan - Prueba del bloque 4 (ficheros y sincronización)
#
# Uso: con el backend arrancado, desde la carpeta backend ejecutar:
#   powershell -ExecutionPolicy Bypass -File pruebas\prueba-bloque4.ps1
#
# Prueba la subida, descarga y borrado de ficheros (JPEG, PNG y PDF) y la
# sincronización del modo sin conexión (subir lote y descargar cambios).
# Crea sus propios documentos con uuid al azar y los borra al terminar,
# así que se puede repetir.
# =====================================================================

$Base = "http://localhost:8080/api"
$script:ok = 0
$script:fallos = 0

# HttpClient de .NET: Windows PowerShell 5.1 no sabe enviar ficheros (multipart) con Invoke-RestMethod
Add-Type -AssemblyName System.Net.Http
$script:http = New-Object System.Net.Http.HttpClient

# Petición JSON. Devuelve @{ Status = código; Body = respuesta }.
# Con Windows PowerShell, cualquier respuesta correcta (200, 201, 204) se devuelve como 200.
function Llamar($Metodo, $Ruta, $Token = $null, $Cuerpo = $null) {
    $cabeceras = @{}
    if ($Token) { $cabeceras["Authorization"] = "Bearer $Token" }
    $parametros = @{ Method = $Metodo; Uri = "$Base$Ruta"; Headers = $cabeceras; ContentType = "application/json; charset=utf-8" }
    if ($Cuerpo) { $parametros["Body"] = [System.Text.Encoding]::UTF8.GetBytes(($Cuerpo | ConvertTo-Json -Depth 8)) }
    try {
        $r = Invoke-RestMethod @parametros
        return @{ Status = 200; Body = $r }
    } catch {
        $codigo = 0
        if ($_.Exception.Response) { $codigo = [int]$_.Exception.Response.StatusCode }
        return @{ Status = $codigo; Body = $null }
    }
}

# Sube un fichero (multipart, campo "fichero"). Devuelve el código HTTP exacto (201, 400, 413...).
function SubirFichero($Token, $DocumentoId, [byte[]]$Bytes, $Nombre, $Mime) {
    try {
        $contenido = New-Object System.Net.Http.MultipartFormDataContent
        $parte = New-Object System.Net.Http.ByteArrayContent(,$Bytes)
        $parte.Headers.ContentType = [System.Net.Http.Headers.MediaTypeHeaderValue]::Parse($Mime)
        $contenido.Add($parte, "fichero", $Nombre)
        $peticion = New-Object System.Net.Http.HttpRequestMessage([System.Net.Http.HttpMethod]::Post, "$Base/documentos/$DocumentoId/ficheros")
        $peticion.Headers.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue("Bearer", $Token)
        $peticion.Content = $contenido
        $r = $script:http.SendAsync($peticion).Result
        $texto = $r.Content.ReadAsStringAsync().Result
        $json = $null
        if ($texto) { try { $json = $texto | ConvertFrom-Json } catch { } }
        return @{ Status = [int]$r.StatusCode; Body = $json }
    } catch {
        return @{ Status = 0; Body = $null }
    }
}

# Descarga un fichero. Devuelve el código, los bytes y el tipo de contenido.
function Descargar($Token, $FicheroId) {
    $peticion = New-Object System.Net.Http.HttpRequestMessage([System.Net.Http.HttpMethod]::Get, "$Base/ficheros/$FicheroId")
    $peticion.Headers.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue("Bearer", $Token)
    $r = $script:http.SendAsync($peticion).Result
    return @{ Status = [int]$r.StatusCode; Bytes = $r.Content.ReadAsByteArrayAsync().Result; Tipo = "$($r.Content.Headers.ContentType.MediaType)" }
}

# Borra un fichero. Devuelve el código HTTP exacto (204, 404...).
function BorrarFichero($Token, $FicheroId) {
    $peticion = New-Object System.Net.Http.HttpRequestMessage([System.Net.Http.HttpMethod]::Delete, "$Base/ficheros/$FicheroId")
    $peticion.Headers.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue("Bearer", $Token)
    return [int]$script:http.SendAsync($peticion).Result.StatusCode
}

# Muestra el resultado de una comprobación y lo cuenta.
function Comprobar($Descripcion, $Condicion) {
    if ($Condicion) {
        Write-Host "  OK     $Descripcion" -ForegroundColor Green
        $script:ok++
    } else {
        Write-Host "  FALLO  $Descripcion" -ForegroundColor Red
        $script:fallos++
    }
}

function Login($Email, $Password) {
    $r = Llamar "POST" "/auth/login" $null @{ email = $Email; password = $Password }
    if ($r.Status -eq 200) { return $r.Body.token }
    return $null
}

# Genera un CIF válido al azar (B + 7 cifras + dígito de control).
function NuevoCif {
    $cifras = "{0:D7}" -f (Get-Random -Minimum 0 -Maximum 9999999)
    $suma = 0
    for ($i = 1; $i -le 7; $i++) {
        $d = [int][string]$cifras[$i - 1]
        if ($i % 2 -eq 0) { $suma += $d } else { $doble = $d * 2; $suma += [int][math]::Floor($doble / 10) + ($doble % 10) }
    }
    $control = (10 - ($suma % 10)) % 10
    return "B$cifras$control"
}

# Instante actual en UTC con formato ISO-8601 (el que espera la sincronización).
function AhoraUtc { return (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ") }

# Un documento del lote de sincronización.
function DocSync($Uuid, $Numero, $Total, $ModificadoEn, $Eliminado = $false, $Nif = $null, $NombreProveedor = $null) {
    return @{
        documento = @{ uuid = $Uuid; tipo = "FACTURA"; numero = $Numero; fechaEmision = $script:hoy; total = $Total }
        modificadoEn = $ModificadoEn; eliminado = $Eliminado
        proveedorNif = $Nif; proveedorNombre = $NombreProveedor
    }
}

function Seccion($Titulo) {
    Write-Host ""
    Write-Host $Titulo -ForegroundColor Cyan
}

Write-Host ""
Write-Host "Prueba del bloque 4 de TuFactuScan" -ForegroundColor Cyan
Write-Host "----------------------------------"

$admin    = Login "admin@tallergotera.es" "Admin1234!"
$empleado = Login "empleado@tallergotera.es" "Empleado1234!"
$huerta   = Login "lahuerta@email.es" "Huerta1234!"
Comprobar "Login de los tres usuarios de prueba" ($admin -and $empleado -and $huerta)
$script:hoy = (Get-Date).ToString("yyyy-MM-dd")
$sufijo = Get-Random -Minimum 10000 -Maximum 99999

# Ficheros de prueba: solo importan sus primeros bytes («firma»)
$jpeg = [byte[]](@(0xFF, 0xD8, 0xFF, 0xE0) + (,0 * 200))
$png  = [byte[]](@(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + (,0 * 200))
$pdf  = [System.Text.Encoding]::ASCII.GetBytes("%PDF-1.4`n% documento de prueba`n")
$falso = [System.Text.Encoding]::UTF8.GetBytes("Esto es texto aunque se llame .jpg")
$enorme = New-Object byte[] (11MB)
$enorme[0] = 0xFF; $enorme[1] = 0xD8; $enorme[2] = 0xFF

# Documento propio del empleado para las pruebas de ficheros
$r = Llamar "POST" "/documentos" $empleado @{ uuid = [guid]::NewGuid().ToString(); tipo = "FACTURA"; numero = "B4-FICH-$sufijo"; fechaEmision = $script:hoy; total = 100 }
$docA = $r.Body.id
Comprobar "Preparación: el empleado crea un documento para adjuntarle ficheros" ($r.Status -eq 200 -and $docA)

# ---------------------------------------------------------------------
Seccion "Ficheros"
# ---------------------------------------------------------------------
$r = SubirFichero $empleado $docA $jpeg "pagina1.jpg" "image/jpeg"
$fichero1 = $r.Body.id
Comprobar "Subir una página JPEG a su documento (201, página 1)" ($r.Status -eq 201 -and $r.Body.pagina -eq 1 -and -not $r.Body.pdf)

$r = SubirFichero $empleado $docA $png "pagina2.png" "image/png"
$fichero2 = $r.Body.id
Comprobar "Subir una segunda página PNG (201, página 2)" ($r.Status -eq 201 -and $r.Body.pagina -eq 2)

$r = Llamar "GET" "/documentos/$docA" $empleado
Comprobar "El detalle del documento muestra sus 2 ficheros" ($r.Status -eq 200 -and @($r.Body.ficheros).Count -eq 2)

$r = Descargar $empleado $fichero1
Comprobar "Descargar la página 1: mismo tamaño y tipo image/jpeg" ($r.Status -eq 200 -and $r.Bytes.Length -eq $jpeg.Length -and $r.Tipo -eq "image/jpeg")

$r = SubirFichero $empleado $docA $falso "factura.jpg" "image/jpeg"
Comprobar "Un texto con extensión .jpg se rechaza por su contenido (400)" ($r.Status -eq 400)

$r = SubirFichero $empleado $docA $pdf "factura.pdf" "application/pdf"
Comprobar "No se mezcla un PDF con páginas escaneadas (409)" ($r.Status -eq 409)

$r = SubirFichero $empleado $docA $enorme "enorme.jpg" "image/jpeg"
Comprobar "Un fichero de más de 10 MB se rechaza (413)" ($r.Status -eq 413)

$r = Descargar $huerta $fichero1
Comprobar "La frutería no puede descargar un fichero del taller (404)" ($r.Status -eq 404)

$r = SubirFichero $empleado 1 $jpeg "ajeno.jpg" "image/jpeg"
Comprobar "El empleado no puede adjuntar ficheros a un documento que no es suyo (403)" ($r.Status -eq 403)

$codigo = BorrarFichero $admin $fichero2
$r = Llamar "GET" "/documentos/$docA" $admin
Comprobar "El admin borra la página 2 (204) y queda 1 fichero" ($codigo -eq 204 -and @($r.Body.ficheros).Count -eq 1)

$r = Descargar $admin $fichero2
Comprobar "Un fichero borrado ya no se puede descargar (404)" ($r.Status -eq 404)

# ---------------------------------------------------------------------
Seccion "Sincronización: subir"
# ---------------------------------------------------------------------
$u1 = [guid]::NewGuid().ToString()
$u2 = [guid]::NewGuid().ToString()
$u3 = [guid]::NewGuid().ToString()
$nifNuevo = NuevoCif
$numero1 = "B4-SYNC-$sufijo"
$marca1 = AhoraUtc

$lote1 = @{ documentos = @( (DocSync $u1 $numero1 120 $marca1 $false $nifNuevo "Proveedor sin conexión S.L.") ) }
$r = Llamar "POST" "/sync/subir" $empleado $lote1
$id1 = $r.Body.resultados[0].id
Comprobar "Documento escaneado sin conexión: CREADO" ($r.Status -eq 200 -and $r.Body.resultados[0].resultado -eq "CREADO" -and $id1)

$r = Llamar "GET" "/proveedores/nif/$nifNuevo" $empleado
Comprobar "El proveedor nuevo leído sin conexión se ha dado de alta por su NIF" ($r.Status -eq 200)
$proveedorNuevo = $r.Body.id

$r = Llamar "POST" "/sync/subir" $empleado $lote1
$listado = Llamar "GET" "/documentos?q=$numero1" $empleado
Comprobar "Reenviar el mismo lote no duplica el documento" ($r.Status -eq 200 -and @("DESCARTADO", "ACTUALIZADO") -contains $r.Body.resultados[0].resultado -and $listado.Body.totalElementos -eq 1)

Start-Sleep -Seconds 2
$r = Llamar "POST" "/sync/subir" $empleado @{ documentos = @( (DocSync $u1 "$numero1-V2" 130 (AhoraUtc)) ) }
$detalle = Llamar "GET" "/documentos/$id1" $empleado
Comprobar "Un cambio más reciente en el móvil: ACTUALIZADO" ($r.Body.resultados[0].resultado -eq "ACTUALIZADO" -and $detalle.Body.numero -eq "$numero1-V2")

$r = Llamar "POST" "/sync/subir" $empleado @{ documentos = @( (DocSync $u1 "VERSION-ANTIGUA" 1 "2020-01-01T10:00:00Z") ) }
$detalle = Llamar "GET" "/documentos/$id1" $empleado
Comprobar "Un cambio más antiguo que el del servidor: DESCARTADO (gana el servidor)" ($r.Body.resultados[0].resultado -eq "DESCARTADO" -and $detalle.Body.numero -eq "$numero1-V2")

$r = Llamar "POST" "/sync/subir" $empleado @{ documentos = @( (DocSync $u2 "B4-SYNC2-$sufijo" 50 (AhoraUtc)), (DocSync $u3 "B4-MAL-$sufijo" -5 (AhoraUtc)) ) }
Comprobar "Lote con un documento erróneo: se guarda el bueno y se rechaza el malo" ($r.Body.aceptados -eq 1 -and $r.Body.rechazados -eq 1 -and $r.Body.resultados[1].resultado -eq "RECHAZADO")

$r = Llamar "POST" "/sync/subir" $empleado @{ documentos = @( (DocSync "7f1c2a10-0000-4000-8000-000000000001" "INTRUSO" 1 (AhoraUtc)) ) }
Comprobar "El empleado no puede modificar por sincronización un documento ajeno: RECHAZADO" ($r.Body.resultados[0].resultado -eq "RECHAZADO")

$r = Llamar "POST" "/sync/subir" $huerta @{ documentos = @( (DocSync $u1 "OTRA-EMPRESA" 1 (AhoraUtc)) ) }
Comprobar "Otra empresa no puede modificar el documento aunque conozca su uuid: RECHAZADO" ($r.Body.resultados[0].resultado -eq "RECHAZADO")

# ---------------------------------------------------------------------
Seccion "Sincronización: descargar cambios"
# ---------------------------------------------------------------------
$r = Llamar "GET" "/sync/cambios" $admin
$uuids = @($r.Body.documentos | ForEach-Object { $_.uuid })
Comprobar "Primera sincronización: todos los documentos y proveedores del taller" ($r.Status -eq 200 -and $r.Body.servidorAhora -and $uuids -contains $u1 -and $uuids -contains "7f1c2a10-0000-4000-8000-000000000001" -and @($r.Body.proveedores).Count -ge 4)
$marca2 = $r.Body.servidorAhora
if ($marca2 -is [datetime]) { $marca2 = $marca2.ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ") }

Start-Sleep -Seconds 2
$r = Llamar "POST" "/sync/subir" $empleado @{ documentos = @( (DocSync $u2 "B4-SYNC2-$sufijo" 50 (AhoraUtc) $true) ) }
Comprobar "Borrar sin conexión un documento ya subido: ELIMINADO" ($r.Body.resultados[0].resultado -eq "ELIMINADO")

$r = Llamar "GET" "/sync/cambios?desde=$marca2" $admin
$uuids = @($r.Body.documentos | ForEach-Object { $_.uuid })
Comprobar "Cambios desde la última sincronización: el borrado llega en «eliminados»" ($r.Status -eq 200 -and @($r.Body.eliminados) -contains $u2 -and -not ($uuids -contains "7f1c2a10-0000-4000-8000-000000000001"))

$r = Llamar "GET" "/sync/cambios" $huerta
$uuids = @($r.Body.documentos | ForEach-Object { $_.uuid })
Comprobar "La frutería solo recibe sus documentos (no los del taller)" ($r.Status -eq 200 -and -not ($uuids -contains $u1) -and -not ($uuids -contains "7f1c2a10-0000-4000-8000-000000000001") -and $uuids -contains "7f1c2a10-0000-4000-8000-000000000006")

$r = Llamar "GET" "/sync/cambios?desde=no-es-una-fecha" $admin
Comprobar "Una fecha mal escrita se rechaza (400)" ($r.Status -eq 400)

# ---------------------------------------------------------------------
# Limpieza: borra lo creado para poder repetir la prueba
# ---------------------------------------------------------------------
Llamar "DELETE" "/documentos/$docA" $admin | Out-Null
Llamar "DELETE" "/documentos/$id1" $admin | Out-Null
if ($proveedorNuevo) { Llamar "DELETE" "/proveedores/$proveedorNuevo" $admin | Out-Null }

Write-Host ""
Write-Host "----------------------------------"
$color = if ($script:fallos -eq 0) { "Green" } else { "Red" }
Write-Host "Resultado: $($script:ok) OK, $($script:fallos) FALLOS" -ForegroundColor $color
Write-Host ""
