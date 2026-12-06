# =====================================================================
# TuFactuScan - Prueba de usuario desactivado y registro de seguridad
#
# Uso: con el backend arrancado DESDE INTELLIJ, desde la carpeta backend:
#   powershell -ExecutionPolicy Bypass -File pruebas\prueba-desactivado.ps1
#
# Comprueba que al desactivar un usuario su token deja de funcionar al
# momento (sin esperar a que caduque), que vuelve a funcionar al reactivarlo
# y que los sucesos quedan en logs\seguridad.log.
# Crea un usuario de prueba y lo deja desactivado al terminar.
# =====================================================================

$Base = "http://localhost:8080/api"
$Log  = "logs\seguridad.log"
$script:ok = 0
$script:fallos = 0

# Lanza una petición y devuelve @{ Status; Body } (también con errores 4xx/5xx).
function Llamar($Metodo, $Ruta, $Token = $null, $Cuerpo = $null) {
    $cabeceras = @{}
    if ($Token) { $cabeceras["Authorization"] = "Bearer $Token" }
    $parametros = @{ Method = $Metodo; Uri = "$Base$Ruta"; Headers = $cabeceras; ContentType = "application/json; charset=utf-8" }
    if ($Cuerpo) { $parametros["Body"] = [System.Text.Encoding]::UTF8.GetBytes(($Cuerpo | ConvertTo-Json -Depth 5)) }
    try {
        $r = Invoke-RestMethod @parametros
        return @{ Status = 200; Body = $r }
    } catch {
        $codigo = 0; $cuerpo = $null
        if ($_.Exception.Response) { $codigo = [int]$_.Exception.Response.StatusCode }
        if ($_.ErrorDetails -and $_.ErrorDetails.Message) {
            try { $cuerpo = $_.ErrorDetails.Message | ConvertFrom-Json } catch { }
        }
        return @{ Status = $codigo; Body = $cuerpo }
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

# Inicia sesión y devuelve el token (o $null si falla).
function Login($Email, $Password) {
    $r = Llamar "POST" "/auth/login" $null @{ email = $Email; password = $Password }
    if ($r.Status -eq 200) { return $r.Body.token }
    return $null
}

Write-Host ""
Write-Host "Prueba de usuario desactivado y registro de seguridad" -ForegroundColor Cyan
Write-Host "-----------------------------------------------------"

# ---------------------------------------------------------------------
Seccion "1. Preparación"
$admin = Login "admin@tallergotera.es" "Admin1234!"
Comprobar "Login del admin del taller" ($admin)

$email    = "desactivado$(Get-Random -Minimum 100000 -Maximum 999999)@prueba.es"
$password = "Prueba1234"
$r = Llamar "POST" "/usuarios" $admin @{ nombre = "Prueba"; apellidos = "Desactivado"; email = $email; password = $password; rol = "EMPLEADO" }
$idUsuario = $r.Body.id
Comprobar "El admin crea un empleado de prueba ($email)" ($r.Status -eq 200 -and $idUsuario)

$token = Login $email $password
$r = Llamar "GET" "/auth/me" $token
Comprobar "El empleado inicia sesión y usa la API con su token" ($token -and $r.Status -eq 200)

# ---------------------------------------------------------------------
Seccion "2. Desactivar: el corte es inmediato"
$r = Llamar "DELETE" "/usuarios/$idUsuario" $admin
Comprobar "El admin desactiva al empleado" ($r.Status -eq 200)

$r = Llamar "GET" "/auth/me" $token
Comprobar "Su token (aún sin caducar) se rechaza al momento: 401 USUARIO_DESACTIVADO" ($r.Status -eq 401 -and $r.Body.error -eq "USUARIO_DESACTIVADO")

$r = Llamar "GET" "/documentos" $token
Comprobar "También se rechaza en cualquier otra ruta (GET /documentos: 401)" ($r.Status -eq 401)

$r = Llamar "POST" "/auth/login" $null @{ email = $email; password = $password }
Comprobar "No puede volver a iniciar sesión (401)" ($r.Status -eq 401)

# ---------------------------------------------------------------------
Seccion "3. Reactivar"
$r = Llamar "PUT" "/usuarios/$idUsuario" $admin @{ nombre = "Prueba"; apellidos = "Desactivado"; rol = "EMPLEADO"; activo = $true }
$r2 = Llamar "GET" "/auth/me" $token
Comprobar "Al reactivarlo, su token vuelve a funcionar al momento" ($r.Status -eq 200 -and $r2.Status -eq 200)

# ---------------------------------------------------------------------
Seccion "4. Acceso sin permiso (403)"
$empleado = Login "empleado@tallergotera.es" "Empleado1234!"
$r = Llamar "GET" "/usuarios" $empleado
Comprobar "Un empleado no puede ver la gestión de usuarios (403)" ($r.Status -eq 403)

# Deja el usuario de prueba desactivado (no se borran usuarios)
$null = Llamar "DELETE" "/usuarios/$idUsuario" $admin

# ---------------------------------------------------------------------
Seccion "5. Registro de seguridad ($Log)"
Start-Sleep -Milliseconds 500
if (Test-Path $Log) {
    $lineas = Get-Content $Log -Encoding UTF8 -Tail 400
    Comprobar "Anota el login fallido del usuario desactivado" (@($lineas | Where-Object { $_ -match "LOGIN_FALLIDO" -and $_ -match [regex]::Escape($email) }).Count -ge 1)
    Comprobar "Anota quién desactivó al usuario" (@($lineas | Where-Object { $_ -match "USUARIO_DESACTIVADO" -and $_ -match "usuario=$idUsuario\b" }).Count -ge 1)
    Comprobar "Anota los intentos de uso del token desactivado" (@($lineas | Where-Object { $_ -match "ACCESO_DESACTIVADO" -and $_ -match "usuario=$idUsuario\b" }).Count -ge 2)
    Comprobar "Anota el acceso sin permiso (403)" (@($lineas | Where-Object { $_ -match "ACCESO_DENEGADO" -and $_ -match "GET /api/usuarios" }).Count -ge 1)
    Write-Host ""
    Write-Host "  Últimas líneas del registro:" -ForegroundColor DarkGray
    $lineas | Select-Object -Last 8 | ForEach-Object { Write-Host "    $_" -ForegroundColor DarkGray }
} else {
    Comprobar "Existe el fichero $Log (si el backend corre en Docker: docker exec tufactuscan-backend tail /app/logs/seguridad.log)" $false
}

# ---------------------------------------------------------------------
Write-Host ""
Write-Host "-----------------------------------------------------"
$color = if ($script:fallos -eq 0) { "Green" } else { "Red" }
Write-Host "Resultado: $($script:ok) OK, $($script:fallos) FALLOS" -ForegroundColor $color
Write-Host ""
