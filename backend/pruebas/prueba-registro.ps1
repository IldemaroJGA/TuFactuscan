# =====================================================================
# TuFactuScan - Prueba del registro de clientes (fase 3)
#
# Uso: con el backend arrancado, desde la carpeta backend ejecutar:
#   powershell -ExecutionPolicy Bypass -File pruebas\prueba-registro.ps1
#
# Prueba POST /api/auth/registro: alta correcta, reglas de negocio
# (NIF válido y único, correo único, contraseñas, privacidad...) y que la
# empresa nueva no ve datos de otras. Cada ejecución registra una empresa
# nueva con un NIF y un correo al azar, así que se puede repetir.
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

# Genera un DNI válido al azar (8 cifras y su letra), para registrar autónomos.
function NuevoDni {
    $numero = Get-Random -Minimum 10000000 -Maximum 99999999
    return "$numero" + "TRWAGMYFPDXBNJZSQVHLCKE"[$numero % 23]
}

# Datos de registro correctos (una S.L.). Se copian y se cambia un campo para cada prueba de error.
function DatosRegistro($Nif, $Email) {
    return @{
        formaJuridica = "SL"; cargo = "ADMINISTRADOR_UNICO"
        nombre = "Prueba"; apellidos = "Registro Automatico"   # sin tilde: PowerShell 5.1 lee mal las tildes del JSON (INC-04)
        email = $Email; password = "Prueba1234"; passwordConfirmacion = "Prueba1234"
        razonSocial = "Empresa de Prueba S.L."; nombreComercial = "Prueba"
        nif = $Nif; emailEmpresa = "facturas.$Email"
        direccion = "C/ Ensayo 1"; codigoPostal = "28001"
        municipio = "Madrid"; provincia = "Madrid"; telefono = "600123456"
        aceptaPrivacidad = $true
    }
}

# Escribe un título de sección.
function Seccion($Titulo) {
    Write-Host ""
    Write-Host $Titulo -ForegroundColor Cyan
}

Write-Host ""
Write-Host "Prueba del registro de clientes" -ForegroundColor Cyan
Write-Host "-------------------------------"

$nif   = NuevoCif
$email = "registro$(Get-Random -Minimum 100000 -Maximum 999999)@prueba.es"

# ---------------------------------------------------------------------
Seccion "Registro correcto"
# ---------------------------------------------------------------------
$r = Llamar "POST" "/auth/registro" $null (DatosRegistro $nif $email)
$token = $r.Body.token
Comprobar "Registro correcto: devuelve el token (201)" ($r.Status -eq 200 -and $token)
Comprobar "El usuario creado es ADMIN de su empresa" ($r.Body.usuario.rol -eq "ADMIN")
Comprobar "La respuesta incluye el NIF de la empresa" ($r.Body.usuario.empresaNif -eq $nif)

$me = (Llamar "GET" "/auth/me" $token).Body
Comprobar "/auth/me devuelve apellidos y nombre comercial" ($me.apellidos -eq "Registro Automatico" -and $me.empresaNombreComercial -eq "Prueba")
Comprobar "Guarda el tipo de empresa (SL) y el cargo del responsable" ($me.empresaFormaJuridica -eq "SL" -and $me.cargo -eq "ADMINISTRADOR_UNICO")
Comprobar "Guarda el correo de la empresa (distinto del de acceso) y su domicilio" ($me.empresaEmail -eq "facturas.$email" -and $me.empresaCodigoPostal -eq "28001" -and $me.empresaMunicipio -eq "Madrid")
Comprobar "Puede iniciar sesión con su correo y contraseña" ($null -ne (Login $email "Prueba1234"))

$taller = (Llamar "POST" "/auth/login" $null @{ email = "admin@tallergotera.es"; password = "Admin1234!" }).Body
Comprobar "El login del taller incluye su NIF (B12345674)" ($taller.usuario.empresaNif -eq "B12345674")

# ---------------------------------------------------------------------
Seccion "Reglas de negocio"
# ---------------------------------------------------------------------
$otroEmail = "otro$(Get-Random -Minimum 100000 -Maximum 999999)@prueba.es"

$r = Llamar "POST" "/auth/registro" $null (DatosRegistro $nif $otroEmail)
Comprobar "Una empresa por NIF: NIF ya registrado (409)" ($r.Status -eq 409)

$r = Llamar "POST" "/auth/registro" $null (DatosRegistro (NuevoCif) $email)
Comprobar "Correo ya registrado (409)" ($r.Status -eq 409)

$d = DatosRegistro "B12345678" $otroEmail
$r = Llamar "POST" "/auth/registro" $null $d
Comprobar "NIF con dígito de control incorrecto (400)" ($r.Status -eq 400)

$d = DatosRegistro (NuevoDni) $otroEmail
$r = Llamar "POST" "/auth/registro" $null $d
Comprobar "Una S.L. con un DNI en lugar de un CIF (400)" ($r.Status -eq 400)

$d = DatosRegistro (NuevoCif) $otroEmail; $d.cargo = "PRESIDENTE"
$r = Llamar "POST" "/auth/registro" $null $d
Comprobar "Un cargo que no es de una S.L. (Presidente/a, propio de una S.A.) (400)" ($r.Status -eq 400)

$d = DatosRegistro (NuevoCif) $otroEmail; $d.passwordConfirmacion = "Distinta1234"
$r = Llamar "POST" "/auth/registro" $null $d
Comprobar "Las contraseñas no coinciden (400)" ($r.Status -eq 400)

$d = DatosRegistro (NuevoCif) $otroEmail; $d.password = "abcdefgh"; $d.passwordConfirmacion = "abcdefgh"
$r = Llamar "POST" "/auth/registro" $null $d
Comprobar "Contraseña sin números (400)" ($r.Status -eq 400)

$d = DatosRegistro (NuevoCif) $otroEmail; $d.aceptaPrivacidad = $false
$r = Llamar "POST" "/auth/registro" $null $d
Comprobar "Sin aceptar la política de privacidad (400)" ($r.Status -eq 400)

$d = DatosRegistro (NuevoCif) $otroEmail; $d.codigoPostal = "99999"
$r = Llamar "POST" "/auth/registro" $null $d
Comprobar "Código postal inexistente (400)" ($r.Status -eq 400)

$d = DatosRegistro (NuevoCif) $otroEmail; $d.telefono = "12345"
$r = Llamar "POST" "/auth/registro" $null $d
Comprobar "Teléfono no válido (400)" ($r.Status -eq 400)

$d = DatosRegistro (NuevoCif) $otroEmail; $d.razonSocial = ""
$r = Llamar "POST" "/auth/registro" $null $d
Comprobar "Falta la razón social (400)" ($r.Status -eq 400)

Comprobar "Ningún intento fallido ha creado la cuenta" ($null -eq (Login $otroEmail "Prueba1234"))

$autonomo = "autonomo$(Get-Random -Minimum 100000 -Maximum 999999)@prueba.es"
$d = DatosRegistro (NuevoDni) $autonomo; $d.formaJuridica = "AUTONOMO"; $d.cargo = "TITULAR"; $d.razonSocial = "Prueba Registro Autonomo"
$r = Llamar "POST" "/auth/registro" $null $d
Comprobar "Un autónomo con su DNI y cargo Titular se registra correctamente" ($r.Status -eq 200 -and $r.Body.usuario.empresaFormaJuridica -eq "AUTONOMO")

# ---------------------------------------------------------------------
Seccion "Aislamiento de la empresa nueva"
# ---------------------------------------------------------------------
$r = Llamar "GET" "/documentos" $token
Comprobar "Empieza sin documentos" ($r.Status -eq 200 -and $r.Body.totalElementos -eq 0)

$r = Llamar "GET" "/proveedores/1" $token
Comprobar "No ve los proveedores del taller (404)" ($r.Status -eq 404)

$r = Llamar "POST" "/proveedores" $token @{ nombre = "Yo mismo"; nif = $nif }
Comprobar "No puede darse de alta como su propio proveedor (400)" ($r.Status -eq 400)

Write-Host ""
Write-Host "-------------------------------"
$color = if ($script:fallos -eq 0) { "Green" } else { "Red" }
Write-Host "Resultado: $($script:ok) OK, $($script:fallos) FALLOS" -ForegroundColor $color
Write-Host ""
