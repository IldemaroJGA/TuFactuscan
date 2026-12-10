# =====================================================================
# TuFactuScan - Prueba de los datos de la empresa (fase 3, administración)
#
# Uso: con el backend arrancado, desde la carpeta backend ejecutar:
#   powershell -ExecutionPolicy Bypass -File pruebas\prueba-empresa.ps1
# Ejecutar sola, con 1 minuto de margen tras otra prueba (límite de peticiones, INC-11).
#
# Prueba /api/empresa: consulta, cambio de contacto y el trámite protegido de
# cambio de datos fiscales (contraseña, motivo, confirmación, fecha «válido
# desde», forma jurídica compatible) y que un empleado no puede usarlo.
# Cada ejecución registra empresas nuevas al azar, así que se puede repetir
# y nunca modifica los datos del taller de prueba.
# =====================================================================

$Base = "http://localhost:8080/api"
$script:ok = 0
$script:fallos = 0

# Lanza una petición y devuelve @{ Status = código; Body = respuesta }.
# Con Windows PowerShell, cualquier respuesta correcta (200, 201, 204) se devuelve como 200.
# En los errores, Body es el JSON del error (para ver qué campo ha fallado).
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
        $cuerpoError = $null
        $texto = $null
        if ($_.Exception.Response) {
            $codigo = [int]$_.Exception.Response.StatusCode
            # Windows PowerShell 5.1 no siempre rellena ErrorDetails: se lee el cuerpo de la respuesta
            try {
                $flujo = $_.Exception.Response.GetResponseStream()
                if ($flujo.CanSeek) { $flujo.Position = 0 }
                $texto = (New-Object System.IO.StreamReader($flujo, [System.Text.Encoding]::UTF8)).ReadToEnd()
            } catch { }
        }
        if (-not $texto -and $_.ErrorDetails) { $texto = $_.ErrorDetails.Message }
        if ($texto) {
            try { $cuerpoError = $texto | ConvertFrom-Json } catch { }
        }
        return @{ Status = $codigo; Body = $cuerpoError }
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

# Indica si un error 400 señala el campo indicado.
function FallaCampo($Respuesta, $Campo) {
    return ($Respuesta.Status -eq 400 -and $Respuesta.Body -and $Respuesta.Body.campos.PSObject.Properties.Name -contains $Campo)
}

# Inicia sesión y devuelve el token.
function Login($Email, $Password) {
    $r = Llamar "POST" "/auth/login" $null @{ email = $Email; password = $Password }
    if ($r.Status -eq 200) { return $r.Body.token }
    return $null
}

# Genera un CIF válido al azar (letra + 7 cifras + dígito de control).
function NuevoCif($Letra = "B") {
    $cifras = "{0:D7}" -f (Get-Random -Minimum 0 -Maximum 9999999)
    $suma = 0
    for ($i = 1; $i -le 7; $i++) {
        $d = [int][string]$cifras[$i - 1]
        if ($i % 2 -eq 0) { $suma += $d } else { $doble = $d * 2; $suma += [int][math]::Floor($doble / 10) + ($doble % 10) }
    }
    $control = (10 - ($suma % 10)) % 10
    return "$Letra$cifras$control"
}

# Genera un DNI válido al azar (8 cifras y su letra), para registrar autónomos.
function NuevoDni {
    $numero = Get-Random -Minimum 10000000 -Maximum 99999999
    return "$numero" + "TRWAGMYFPDXBNJZSQVHLCKE"[$numero % 23]
}

# Registra una empresa nueva y devuelve el token de su administrador.
function Registrar($Nif, $Email, $Forma, $Cargo) {
    $datos = @{
        formaJuridica = $Forma; cargo = $Cargo
        nombre = "Prueba"; apellidos = "Empresa Automatica"   # sin tilde: PowerShell 5.1 lee mal las tildes del JSON (INC-04)
        email = $Email; password = "Prueba1234"; passwordConfirmacion = "Prueba1234"
        razonSocial = "Empresa de Prueba S.L."; nombreComercial = "Prueba"
        nif = $Nif; emailEmpresa = "facturas.$Email"
        direccion = "C/ Ensayo 1"; codigoPostal = "28001"
        municipio = "Madrid"; provincia = "Madrid"; telefono = "600123456"
        aceptaPrivacidad = $true
    }
    return (Llamar "POST" "/auth/registro" $null $datos).Body.token
}

# Cambio de datos fiscales correcto (traslado). Se copia y se cambia un campo para cada prueba.
function CambioFiscal($Dias) {
    return @{
        razonSocial = "Empresa de Prueba S.L."; formaJuridica = "SL"
        direccion = "Av. de la Industria 5"; codigoPostal = "28108"
        municipio = "Alcobendas"; provincia = "Madrid"
        validoDesde = (Get-Date).AddDays($Dias).ToString("yyyy-MM-dd")
        motivo = "Traslado a nueva nave"; password = "Prueba1234"; confirmaDocumentacion = $true
    }
}

# Escribe un título de sección.
function Seccion($Titulo) {
    Write-Host ""
    Write-Host $Titulo -ForegroundColor Cyan
}

Write-Host ""
Write-Host "Prueba de los datos de la empresa" -ForegroundColor Cyan
Write-Host "---------------------------------"

$nif   = NuevoCif
$email = "empresa$(Get-Random -Minimum 100000 -Maximum 999999)@prueba.es"
$admin = Registrar $nif $email "SL" "ADMINISTRADOR_UNICO"

$emailEmpleado = "empleado.$email"
$null = Llamar "POST" "/usuarios" $admin @{ nombre = "Empleado"; apellidos = "Prueba"; email = $emailEmpleado; password = "Prueba1234"; rol = "EMPLEADO" }
$empleado = Login $emailEmpleado "Prueba1234"
Comprobar "Preparación: empresa S.L. registrada y empleado creado" ($admin -and $empleado)

# ---------------------------------------------------------------------
Seccion "Consulta"
# ---------------------------------------------------------------------
$r = Llamar "GET" "/empresa" $admin
Comprobar "El administrador consulta su empresa (NIF $nif)" ($r.Status -eq 200 -and $r.Body.nif -eq $nif)
Comprobar "El historial empieza con la versión 1 «Alta de la empresa»" (@($r.Body.historial).Count -eq 1 -and $r.Body.historial[0].motivo -eq "Alta de la empresa")

$r = Llamar "GET" "/empresa" $empleado
Comprobar "Un empleado no puede consultar la pantalla de empresa (403)" ($r.Status -eq 403)

$r = Llamar "GET" "/empresa/datos-fiscales" $empleado
Comprobar "Un empleado sí recibe el historial fiscal (lo necesita la app)" ($r.Status -eq 200 -and @($r.Body).Count -eq 1)

# ---------------------------------------------------------------------
Seccion "Datos de contacto"
# ---------------------------------------------------------------------
$r = Llamar "PUT" "/empresa/contacto" $admin @{ nombreComercial = "Prueba Nueva"; email = "contacto.$email"; telefono = "910000000" }
Comprobar "El administrador cambia el contacto directamente" ($r.Status -eq 200 -and $r.Body.telefono -eq "910000000" -and $r.Body.nombreComercial -eq "Prueba Nueva")

$r = Llamar "PUT" "/empresa/contacto" $admin @{ email = "contacto.$email"; telefono = "12345" }
Comprobar "Teléfono no válido (400)" (FallaCampo $r "telefono")

$r = Llamar "PUT" "/empresa/contacto" $empleado @{ email = "contacto.$email"; telefono = "910000000" }
Comprobar "Un empleado no puede cambiar el contacto (403)" ($r.Status -eq 403)

# ---------------------------------------------------------------------
Seccion "Trámite protegido: reglas"
# ---------------------------------------------------------------------
$r = Llamar "POST" "/empresa/datos-fiscales" $empleado (CambioFiscal 30)
Comprobar "Un empleado no puede cambiar los datos fiscales (403)" ($r.Status -eq 403)

$d = CambioFiscal 30; $d.password = "Incorrecta123"
$r = Llamar "POST" "/empresa/datos-fiscales" $admin $d
Comprobar "Contraseña incorrecta (400 en password)" (FallaCampo $r "password")

$d = CambioFiscal 30; $d.motivo = ""
$r = Llamar "POST" "/empresa/datos-fiscales" $admin $d
Comprobar "Sin motivo (400 en motivo)" (FallaCampo $r "motivo")

$d = CambioFiscal 30; $d.confirmaDocumentacion = $false
$r = Llamar "POST" "/empresa/datos-fiscales" $admin $d
Comprobar "Sin confirmar la documentación (400)" (FallaCampo $r "confirmaDocumentacion")

$r = Llamar "POST" "/empresa/datos-fiscales" $admin (CambioFiscal 0)
Comprobar "Fecha igual a la del alta: no reescribe el pasado (400 en validoDesde)" (FallaCampo $r "validoDesde")

$r = Llamar "POST" "/empresa/datos-fiscales" $admin (CambioFiscal 400)
Comprobar "Fecha a más de un año vista (400 en validoDesde)" (FallaCampo $r "validoDesde")

$d = CambioFiscal 30; $d.direccion = "C/ Ensayo 1"; $d.codigoPostal = "28001"; $d.municipio = "Madrid"
$r = Llamar "POST" "/empresa/datos-fiscales" $admin $d
Comprobar "Datos iguales a los vigentes (400)" (FallaCampo $r "datos")

$d = CambioFiscal 30; $d.codigoPostal = "99999"
$r = Llamar "POST" "/empresa/datos-fiscales" $admin $d
Comprobar "Código postal inexistente (400)" (FallaCampo $r "codigoPostal")

$r = Llamar "GET" "/empresa" $admin
Comprobar "Ningún intento fallido ha creado una versión" (@($r.Body.historial).Count -eq 1)

# ---------------------------------------------------------------------
Seccion "Trámite protegido: cambios correctos"
# ---------------------------------------------------------------------
$r = Llamar "POST" "/empresa/datos-fiscales" $admin (CambioFiscal 30)
Comprobar "Traslado válido dentro de 30 días: crea la versión 2 (201)" ($r.Status -eq 200 -and @($r.Body.historial).Count -eq 2 -and $r.Body.historial[0].codigoPostal -eq "28108")
Comprobar "Queda registrado quién hizo el cambio y por qué" ($r.Body.historial[0].usuario -like "Prueba*" -and $r.Body.historial[0].motivo -eq "Traslado a nueva nave")
Comprobar "Hasta esa fecha siguen vigentes los datos actuales (CP 28001)" ($r.Body.codigoPostal -eq "28001")

$me = (Llamar "GET" "/auth/me" $admin).Body
Comprobar "/auth/me también sigue con el domicilio vigente" ($me.empresaCodigoPostal -eq "28001")

$r = Llamar "POST" "/empresa/datos-fiscales" $admin (CambioFiscal 20)
Comprobar "Un cambio anterior al último registrado (400 en validoDesde)" (FallaCampo $r "validoDesde")

$d = CambioFiscal 60; $d.formaJuridica = "SA"; $d.razonSocial = "Empresa de Prueba S.A."; $d.motivo = "Transformacion en S.A."
$r = Llamar "POST" "/empresa/datos-fiscales" $admin $d
Comprobar "Transformación de S.L. en S.A. con el mismo NIF (201)" ($r.Status -eq 200 -and $r.Body.historial[0].formaJuridica -eq "SA")
Comprobar "El NIF no ha cambiado" ($r.Body.nif -eq $nif)

$r = Llamar "GET" "/empresa/datos-fiscales" $empleado
Comprobar "El empleado recibe las 3 versiones, la más reciente primero" (@($r.Body).Count -eq 3 -and $r.Body[0].formaJuridica -eq "SA")

# ---------------------------------------------------------------------
Seccion "Autónomo"
# ---------------------------------------------------------------------
$emailAutonomo = "autonomo$(Get-Random -Minimum 100000 -Maximum 999999)@prueba.es"
$autonomo = Registrar (NuevoDni) $emailAutonomo "AUTONOMO" "TITULAR"
$d = CambioFiscal 30; $d.formaJuridica = "SL"
$r = Llamar "POST" "/empresa/datos-fiscales" $autonomo $d
Comprobar "Un autónomo no puede pasar a S.L.: es otra empresa (400 en formaJuridica)" (FallaCampo $r "formaJuridica")

$d = CambioFiscal 30; $d.formaJuridica = "AUTONOMO"; $d.razonSocial = "Prueba Autonomo"
$r = Llamar "POST" "/empresa/datos-fiscales" $autonomo $d
Comprobar "Un autónomo sí puede trasladar su domicilio fiscal (201)" ($r.Status -eq 200 -and @($r.Body.historial).Count -eq 2)

Write-Host ""
Write-Host "---------------------------------"
$color = if ($script:fallos -eq 0) { "Green" } else { "Red" }
Write-Host "Resultado: $($script:ok) OK, $($script:fallos) FALLOS" -ForegroundColor $color
Write-Host ""
