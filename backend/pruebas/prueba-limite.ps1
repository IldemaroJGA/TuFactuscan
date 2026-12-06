# =====================================================================
# TuFactuScan - Prueba del límite de peticiones (Fase 3, seguridad)
#
# Uso: con el backend arrancado, desde la carpeta backend ejecutar:
#   powershell -ExecutionPolicy Bypass -File pruebas\prueba-limite.ps1
#
# Ejecútala LA ÚLTIMA: provoca a propósito el bloqueo del login desde tu IP
# (unos segundos) y el de las subidas del empleado de prueba.
#
# Límites por defecto (application.yml): login y registro 20/min por IP,
# subidas 30/min por usuario, resto 120/min por usuario.
# =====================================================================

$Base = "http://localhost:8080/api"
$script:ok = 0
$script:fallos = 0

# Lanza una petición y devuelve @{ Status; Body; RetryAfter }.
# Con 4xx/5xx Invoke-RestMethod lanza excepción: se captura y se lee la
# cabecera Retry-After y el cuerpo JSON del error.
function Llamar($Metodo, $Ruta, $Token = $null, $Cuerpo = $null) {
    $cabeceras = @{}
    if ($Token) { $cabeceras["Authorization"] = "Bearer $Token" }
    $parametros = @{ Method = $Metodo; Uri = "$Base$Ruta"; Headers = $cabeceras; ContentType = "application/json; charset=utf-8" }
    if ($Cuerpo) { $parametros["Body"] = [System.Text.Encoding]::UTF8.GetBytes(($Cuerpo | ConvertTo-Json -Depth 5)) }
    try {
        $r = Invoke-RestMethod @parametros
        return @{ Status = 200; Body = $r; RetryAfter = $null }
    } catch {
        $codigo = 0; $espera = $null; $cuerpo = $null
        $resp = $_.Exception.Response
        if ($resp) {
            $codigo = [int]$resp.StatusCode
            try { $espera = $resp.Headers["Retry-After"] } catch { }
            if (-not $espera) { try { $espera = $resp.Headers.RetryAfter.Delta.TotalSeconds } catch { } }
        }
        if ($_.ErrorDetails -and $_.ErrorDetails.Message) {
            try { $cuerpo = $_.ErrorDetails.Message | ConvertFrom-Json } catch { }
        }
        return @{ Status = $codigo; Body = $cuerpo; RetryAfter = $espera }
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

function Seccion($Titulo) {
    Write-Host ""
    Write-Host $Titulo -ForegroundColor Cyan
}

# Repite una petición hasta recibir 429 (o hasta $Maximo intentos).
# Devuelve @{ Intento (número del primer 429, 0 si no llega); Anteriores (códigos previos); Respuesta (la del 429) }
function HastaBloqueo($Maximo, [scriptblock]$Peticion) {
    $anteriores = @()
    for ($i = 1; $i -le $Maximo; $i++) {
        $r = & $Peticion
        if ($r.Status -eq 429) { return @{ Intento = $i; Anteriores = $anteriores; Respuesta = $r } }
        $anteriores += $r.Status
    }
    return @{ Intento = 0; Anteriores = $anteriores; Respuesta = $null }
}

# Inicia sesión y devuelve el token (o $null si falla).
function Login($Email, $Password) {
    $r = Llamar "POST" "/auth/login" $null @{ email = $Email; password = $Password }
    if ($r.Status -eq 200) { return $r.Body.token }
    return $null
}

Write-Host ""
Write-Host "Prueba del límite de peticiones de TuFactuScan" -ForegroundColor Cyan
Write-Host "----------------------------------------------"

# ---------------------------------------------------------------------
Seccion "1. Uso normal"
$admin    = Login "admin@tallergotera.es" "Admin1234!"
$empleado = Login "empleado@tallergotera.es" "Empleado1234!"
Comprobar "Login del admin y del empleado" ($admin -and $empleado)

$codigos = @()
for ($i = 1; $i -le 10; $i++) { $codigos += (Llamar "GET" "/auth/me" $admin).Status }
Comprobar "10 consultas seguidas de un usuario normal: ninguna se bloquea" (($codigos | Where-Object { $_ -ne 200 }).Count -eq 0)

# ---------------------------------------------------------------------
Seccion "2. Carga masiva (subidas: 30 por minuto y usuario)"
$vacio = @{ documentos = @() }
$s = HastaBloqueo 40 { Llamar "POST" "/sync/subir" $empleado $vacio }
Comprobar "Subidas en bucle: el servidor responde 429 antes del envío 32 (llegó en el $($s.Intento))" ($s.Intento -ge 1 -and $s.Intento -le 31)
Comprobar "Antes del bloqueo todas las subidas fueron correctas (200)" (($s.Anteriores | Where-Object { $_ -ne 200 }).Count -eq 0)
Comprobar "El 429 indica cuántos segundos esperar (Retry-After = $($s.Respuesta.RetryAfter))" ($s.Respuesta -and [int]$s.Respuesta.RetryAfter -ge 1)

$r = Llamar "GET" "/auth/me" $empleado
Comprobar "Con las subidas bloqueadas, el mismo usuario puede seguir consultando" ($r.Status -eq 200)

$r = Llamar "POST" "/sync/subir" $admin $vacio
Comprobar "Otro usuario de la misma empresa no se ve afectado (se cuenta por usuario)" ($r.Status -eq 200)

# ---------------------------------------------------------------------
Seccion "3. Fuerza bruta en el login (20 por minuto e IP)"
$falso = @{ email = "fuerza.bruta@prueba.es"; password = "ProbandoClaves1" }
$l = HastaBloqueo 30 { Llamar "POST" "/auth/login" $null $falso }
Comprobar "Logins fallidos en bucle: 429 antes del intento 22 (llegó en el $($l.Intento))" ($l.Intento -ge 1 -and $l.Intento -le 21)
Comprobar "Antes del bloqueo, cada intento fallido fue rechazado (401)" (($l.Anteriores | Where-Object { $_ -ne 401 }).Count -eq 0)
Comprobar "Respuesta 429 con error DEMASIADAS_PETICIONES y Retry-After" ($l.Respuesta -and $l.Respuesta.Body.error -eq "DEMASIADAS_PETICIONES" -and [int]$l.Respuesta.RetryAfter -ge 1)

$r = Llamar "POST" "/auth/login" $null @{ email = "admin@tallergotera.es"; password = "Admin1234!" }
Comprobar "Mientras dura el bloqueo, ni con la contraseña correcta se entra desde esa IP" ($r.Status -eq 429)

# ---------------------------------------------------------------------
Seccion "4. Recuperación"
$espera = [int]$r.RetryAfter + 1
if ($espera -lt 2) { $espera = 4 }
Write-Host "  Esperando $espera segundos (Retry-After)..."
Start-Sleep -Seconds $espera
$tokenNuevo = Login "admin@tallergotera.es" "Admin1234!"
Comprobar "Pasado el tiempo de espera se puede volver a iniciar sesión" ($tokenNuevo)

# ---------------------------------------------------------------------
Write-Host ""
Write-Host "----------------------------------------------"
$color = if ($script:fallos -eq 0) { "Green" } else { "Red" }
Write-Host "Resultado: $($script:ok) OK, $($script:fallos) FALLOS" -ForegroundColor $color
Write-Host ""
