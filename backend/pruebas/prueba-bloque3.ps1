# =====================================================================
# TuFactuScan - Prueba de los endpoints del bloque 3
#
# Uso: con el backend arrancado, desde la carpeta backend ejecutar:
#   powershell -ExecutionPolicy Bypass -File pruebas\prueba-bloque3.ps1
#
# Prueba proveedores, documentos (filtros, permisos, estado, vinculación)
# y gestión de usuarios. Se puede ejecutar varias veces: lo que crea lo
# borra o lo desactiva al terminar.
# =====================================================================

$Base = "http://localhost:8080/api"
$script:ok = 0
$script:fallos = 0

# Lanza una petición y devuelve @{ Status = código; Body = respuesta }.
# Con Windows PowerShell, cualquier respuesta correcta (200, 201, 204) se devuelve como 200.
function Llamar($Metodo, $Ruta, $Token = $null, $Cuerpo = $null) {
    $cabeceras = @{}
    if ($Token) { $cabeceras["Authorization"] = "Bearer $Token" }
    $parametros = @{ Method = $Metodo; Uri = "$Base$Ruta"; Headers = $cabeceras; ContentType = "application/json; charset=utf-8" }
    if ($Cuerpo) { $parametros["Body"] = [System.Text.Encoding]::UTF8.GetBytes(($Cuerpo | ConvertTo-Json -Depth 5)) }
    try {
        $r = Invoke-RestMethod @parametros
        return @{ Status = 200; Body = $r }
    } catch {
        $codigo = 0
        if ($_.Exception.Response) { $codigo = [int]$_.Exception.Response.StatusCode }
        return @{ Status = $codigo; Body = $null }
    }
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

# Inicia sesión y devuelve el token.
function Login($Email, $Password) {
    $r = Llamar "POST" "/auth/login" $null @{ email = $Email; password = $Password }
    if ($r.Status -eq 200) { return $r.Body.token }
    return $null
}

# Genera un CIF válido al azar (B + 7 cifras + dígito de control), para no repetir NIF entre ejecuciones.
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

# Escribe un título de sección.
function Seccion($Titulo) {
    Write-Host ""
    Write-Host $Titulo -ForegroundColor Cyan
}

Write-Host ""
Write-Host "Prueba del bloque 3 de TuFactuScan" -ForegroundColor Cyan
Write-Host "----------------------------------"

$admin    = Login "admin@tallergotera.es" "Admin1234!"
$empleado = Login "empleado@tallergotera.es" "Empleado1234!"
$huerta   = Login "lahuerta@email.es" "Huerta1234!"
Comprobar "Login de los tres usuarios de prueba" ($admin -and $empleado -and $huerta)
$hoy = (Get-Date).ToString("yyyy-MM-dd")

# ---------------------------------------------------------------------
Seccion "Proveedores"
# ---------------------------------------------------------------------
$r = Llamar "GET" "/proveedores" $admin
Comprobar "El taller tiene sus 3 proveedores" ($r.Status -eq 200 -and @($r.Body).Count -eq 3)

$r = Llamar "GET" "/proveedores/nif/A11111119" $empleado
Comprobar "Buscar proveedor por NIF (tras el OCR)" ($r.Status -eq 200 -and $r.Body.id -eq 1)

$r = Llamar "POST" "/proveedores" $admin @{ nombre = "Duplicado"; nif = "A11111119" }
Comprobar "No se puede repetir un NIF en la empresa (409)" ($r.Status -eq 409)

$r = Llamar "POST" "/proveedores" $admin @{ nombre = "Sin NIF válido"; nif = "1234" }
Comprobar "NIF con formato incorrecto se rechaza (400)" ($r.Status -eq 400)

$r = Llamar "POST" "/proveedores" $admin @{ nombre = "Control incorrecto"; nif = "B12345678" }
Comprobar "NIF con letra o dígito de control incorrecto se rechaza (400)" ($r.Status -eq 400)

$r = Llamar "POST" "/proveedores" $admin @{ nombre = "Mi propia empresa"; nif = "B12345674" }
Comprobar "El NIF de la propia empresa no puede ser de un proveedor (400)" ($r.Status -eq 400)

$nifNuevo = NuevoCif
$r = Llamar "POST" "/proveedores" $empleado @{ nombre = "Proveedor de prueba"; nif = $nifNuevo }
$proveedorNuevo = $r.Body.id
Comprobar "Un empleado puede crear un proveedor" ($r.Status -eq 200 -and $proveedorNuevo)

$r = Llamar "DELETE" "/proveedores/$proveedorNuevo" $empleado
Comprobar "Un empleado no puede borrar proveedores (403)" ($r.Status -eq 403)

$r = Llamar "DELETE" "/proveedores/$proveedorNuevo" $admin
Comprobar "El admin sí puede borrarlo" ($r.Status -eq 200)

$r = Llamar "GET" "/proveedores/1" $huerta
Comprobar "La frutería no ve proveedores del taller (404)" ($r.Status -eq 404)

# ---------------------------------------------------------------------
Seccion "Documentos: listado y filtros"
# ---------------------------------------------------------------------
$r = Llamar "GET" "/documentos" $admin
Comprobar "El taller tiene 5 documentos" ($r.Status -eq 200 -and $r.Body.totalElementos -eq 5)

$r = Llamar "GET" "/documentos?tipo=ALBARAN" $admin
Comprobar "Filtro por tipo: 2 albaranes" ($r.Body.totalElementos -eq 2)

$r = Llamar "GET" "/documentos?desde=2026-11-01" $admin
Comprobar "Filtro por fecha: 1 documento desde el 1 de noviembre" ($r.Body.totalElementos -eq 1)

$r = Llamar "GET" "/documentos?importeMin=500" $admin
Comprobar "Filtro por importe: 2 documentos de 500 € o más" ($r.Body.totalElementos -eq 2)

$r = Llamar "GET" "/documentos?tipo=XYZ" $admin
Comprobar "Un filtro con valor no válido se rechaza (400)" ($r.Status -eq 400)

$r = Llamar "GET" "/documentos/1" $admin
Comprobar "Detalle de la factura con sus 2 albaranes" ($r.Status -eq 200 -and @($r.Body.albaranes).Count -eq 2)

$r = Llamar "GET" "/documentos/1" $huerta
Comprobar "La frutería no ve documentos del taller (404)" ($r.Status -eq 404)

# ---------------------------------------------------------------------
Seccion "Documentos: crear, editar y permisos"
# ---------------------------------------------------------------------
$nuevo = @{
    uuid = [guid]::NewGuid().ToString(); tipo = "ALBARAN"; proveedorId = 1
    numero = "A-PRUEBA"; fechaEmision = $hoy; baseImponible = 41.32; cuotaIva = 8.68; total = 50.00
    lineas = @(@{ descripcion = "Bombilla H7"; cantidad = 2; precioUnitario = 20.66; ivaPorcentaje = 21; importe = 41.32 })
}
$r = Llamar "POST" "/documentos" $empleado $nuevo
$docNuevo = $r.Body.id
Comprobar "El empleado crea un albarán con una línea" ($r.Status -eq 200 -and $docNuevo -and @($r.Body.lineas).Count -eq 1)

$r = Llamar "POST" "/documentos" $empleado $nuevo
Comprobar "El mismo uuid no se puede subir dos veces (409)" ($r.Status -eq 409)

$nuevo.total = -5
$r = Llamar "POST" "/documentos" $empleado $nuevo
Comprobar "Un total negativo se rechaza (400)" ($r.Status -eq 400)
$nuevo.total = 50.00

$nuevo.observaciones = "Editado por el empleado"
$r = Llamar "PUT" "/documentos/$docNuevo" $empleado $nuevo
Comprobar "El empleado puede editar su propio documento" ($r.Status -eq 200 -and $r.Body.observaciones -eq "Editado por el empleado")

$r = Llamar "PUT" "/documentos/5" $empleado @{ uuid = [guid]::NewGuid().ToString(); tipo = "FACTURA"; total = 1 }
Comprobar "El empleado no puede editar documentos de otros (403)" ($r.Status -eq 403)

$r = Llamar "PATCH" "/documentos/$docNuevo/estado" $empleado @{ estado = "PAGADO" }
Comprobar "El empleado no puede cambiar el estado (403)" ($r.Status -eq 403)

$r = Llamar "PATCH" "/documentos/$docNuevo/estado" $admin @{ estado = "REVISADO" }
Comprobar "El admin cambia el estado a REVISADO" ($r.Status -eq 200 -and $r.Body.estado -eq "REVISADO")

# ---------------------------------------------------------------------
Seccion "Vinculación de albaranes"
# ---------------------------------------------------------------------
$r = Llamar "PUT" "/documentos/1/albaranes" $admin @{ albaranIds = @($docNuevo) }
Comprobar "Vincular un tercer albarán: ya no cuadra (655 frente a 605)" ($r.Status -eq 200 -and $r.Body.cuadra -eq $false -and $r.Body.sumaAlbaranes -eq 655)

$r = Llamar "DELETE" "/documentos/1/albaranes/$docNuevo" $admin
Comprobar "Desvincularlo: vuelve a cuadrar" ($r.Status -eq 200 -and $r.Body.cuadra -eq $true)

$r = Llamar "PUT" "/documentos/4/albaranes" $admin @{ albaranIds = @(2) }
Comprobar "Un albarán de otro proveedor no se puede vincular (409)" ($r.Status -eq 409)

$r = Llamar "PUT" "/documentos/1/albaranes" $admin @{ albaranIds = @(4) }
Comprobar "Una factura no se puede vincular como albarán (409)" ($r.Status -eq 409)

$r = Llamar "PUT" "/documentos/1/albaranes" $empleado @{ albaranIds = @($docNuevo) }
Comprobar "El empleado no puede vincular (403)" ($r.Status -eq 403)

# ---------------------------------------------------------------------
Seccion "Borrado lógico"
# ---------------------------------------------------------------------
$r = Llamar "DELETE" "/documentos/$docNuevo" $empleado
Comprobar "El empleado borra su documento" ($r.Status -eq 200)

$r = Llamar "GET" "/documentos/$docNuevo" $admin
Comprobar "Un documento borrado ya no aparece (404)" ($r.Status -eq 404)

# ---------------------------------------------------------------------
Seccion "Gestión de usuarios"
# ---------------------------------------------------------------------
$emailNuevo = "prueba" + (Get-Random -Maximum 999999) + "@tallergotera.es"
$r = Llamar "POST" "/usuarios" $admin @{ nombre = "Prueba"; email = $emailNuevo; password = "corta"; rol = "EMPLEADO" }
Comprobar "Una contraseña débil se rechaza (400)" ($r.Status -eq 400)

$r = Llamar "POST" "/usuarios" $admin @{ nombre = "Prueba"; email = $emailNuevo; password = "Prueba1234"; rol = "EMPLEADO" }
$usuarioNuevo = $r.Body.id
Comprobar "El admin da de alta un empleado" ($r.Status -eq 200 -and $usuarioNuevo)

$r = Llamar "POST" "/usuarios" $empleado @{ nombre = "X"; email = "x@x.es"; password = "Prueba1234"; rol = "ADMIN" }
Comprobar "Un empleado no puede crear usuarios (403)" ($r.Status -eq 403)

$tokenNuevo = Login $emailNuevo "Prueba1234"
Comprobar "El nuevo empleado puede iniciar sesión" ($null -ne $tokenNuevo)

$r = Llamar "PUT" "/usuarios/me/password" $tokenNuevo @{ passwordActual = "Prueba1234"; passwordNueva = "Nueva12345" }
Comprobar "Cambia su propia contraseña" ($r.Status -eq 200)

$me = (Llamar "GET" "/auth/me" $admin).Body
$r = Llamar "DELETE" "/usuarios/$($me.id)" $admin
Comprobar "El admin no puede desactivarse a sí mismo (409)" ($r.Status -eq 409)

$r = Llamar "DELETE" "/usuarios/$usuarioNuevo" $admin
Comprobar "El admin desactiva al nuevo empleado" ($r.Status -eq 200)

$tokenNuevo = Login $emailNuevo "Nueva12345"
Comprobar "Un usuario desactivado ya no puede entrar" ($null -eq $tokenNuevo)

Write-Host ""
Write-Host "----------------------------------"
$color = if ($script:fallos -eq 0) { "Green" } else { "Red" }
Write-Host "Resultado: $($script:ok) OK, $($script:fallos) FALLOS" -ForegroundColor $color
Write-Host ""
