package com.tufactuscan.auth;

import com.tufactuscan.auth.dto.LoginRequest;
import com.tufactuscan.auth.dto.LoginResponse;
import com.tufactuscan.auth.dto.RegistroRequest;
import com.tufactuscan.comun.error.ConflictoException;
import com.tufactuscan.comun.error.CredencialesInvalidasException;
import com.tufactuscan.comun.error.DatosInvalidosException;
import com.tufactuscan.comun.error.NoEncontradoException;
import com.tufactuscan.comun.seguridad.RegistroSeguridad;
import com.tufactuscan.comun.seguridad.TokenService;
import com.tufactuscan.comun.seguridad.UsuarioActual;
import com.tufactuscan.comun.validacion.ValidadorNif;
import com.tufactuscan.empresa.Empresa;
import com.tufactuscan.empresa.EmpresaRepository;
import com.tufactuscan.empresa.EmpresaService;
import com.tufactuscan.usuario.Rol;
import com.tufactuscan.usuario.Usuario;
import com.tufactuscan.usuario.UsuarioRepository;
import com.tufactuscan.usuario.dto.UsuarioResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Lógica de autenticación: registro de clientes, comprobar credenciales y emitir el token.
 *
 * <p>Uso: lo llama {@link AuthController}. Separar la lógica del controlador
 * permite probarla sin HTTP y mantener el controlador pequeño.</p>
 */
@Service
public class AuthService {

    /**
     * Hash BCrypt de una contraseña cualquiera. Si el email no existe se
     * compara contra él igualmente, para que la respuesta tarde lo mismo y
     * no se pueda averiguar qué emails están registrados midiendo el tiempo.
     */
    private static final String HASH_FALSO =
            "$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5BWXu7Z0O8d3gF9nC2cB2Q5V1wQ8a";

    /**
     * Versión vigente de la política de privacidad. Se guarda con cada
     * aceptación; si el texto cambia, se sube la versión y se puede pedir
     * de nuevo el consentimiento (RGPD).
     */
    public static final String VERSION_PRIVACIDAD = "1.0";

    private final UsuarioRepository usuarios;
    private final EmpresaRepository empresas;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final RegistroSeguridad registro;
    private final EmpresaService empresaService;

    public AuthService(UsuarioRepository usuarios, EmpresaRepository empresas,
                       PasswordEncoder passwordEncoder, TokenService tokenService,
                       RegistroSeguridad registro, EmpresaService empresaService) {
        this.usuarios = usuarios;
        this.empresas = empresas;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.registro = registro;
        this.empresaService = empresaService;
    }

    /**
     * Registra un cliente nuevo: crea su empresa y su primer usuario, con rol
     * ADMIN, en una sola transacción (o se crean los dos o ninguno). Devuelve
     * el token, así la sesión queda iniciada sin volver a escribir la contraseña.
     *
     * <p>Reglas de negocio:</p>
     * <ul>
     *   <li>Las dos contraseñas deben coincidir.</li>
     *   <li>El identificador debe ser válido (letra o dígito de control) y el que
     *       corresponde al tipo de empresa: DNI/NIE para un autónomo, CIF con B
     *       para una S.L. y con A para una S.A.</li>
     *   <li>El cargo del responsable debe ser propio de ese tipo de empresa.</li>
     *   <li>Una empresa por NIF: si ya existe, debe pedir acceso a su administrador.</li>
     *   <li>El correo no puede estar usado por otro usuario.</li>
     *   <li>Se guarda la fecha y la versión de la política de privacidad aceptada.</li>
     *   <li>Se crea la versión 1 del historial de datos fiscales («Alta de la empresa»).</li>
     * </ul>
     *
     * @throws DatosInvalidosException 400 si las contraseñas no coinciden, el identificador no es
     *         válido para el tipo de empresa o el cargo no es de ese tipo
     * @throws ConflictoException      409 si el NIF o el correo ya están registrados
     */
    @Transactional
    public LoginResponse registrar(RegistroRequest datos) {
        if (!datos.password().equals(datos.passwordConfirmacion())) {
            throw new DatosInvalidosException("passwordConfirmacion", "Las contraseñas no coinciden");
        }
        String nif = ValidadorNif.normalizar(datos.nif());
        if (!datos.formaJuridica().identificadorValido(nif)) {
            throw new DatosInvalidosException("nif", "Introduzca un número de identificador válido");
        }
        if (!datos.formaJuridica().admite(datos.cargo())) {
            throw new DatosInvalidosException("cargo", "El cargo elegido no corresponde al tipo de empresa");
        }
        if (empresas.existsByNif(nif)) {
            throw new ConflictoException("Esta empresa ya está registrada. Pide acceso a su administrador");
        }
        String email = datos.email().trim().toLowerCase(Locale.ROOT);
        if (usuarios.existsByEmail(email)) {
            throw new ConflictoException("Ya existe una cuenta con el correo " + email);
        }

        Empresa empresa = new Empresa(datos.razonSocial().trim(), nif);
        empresa.setNombreComercial(textoOpcional(datos.nombreComercial()));
        empresa.setFormaJuridica(datos.formaJuridica());
        empresa.setDireccion(datos.direccion().trim());
        empresa.setCodigoPostal(datos.codigoPostal().trim());
        empresa.setMunicipio(datos.municipio().trim());
        empresa.setProvincia(datos.provincia().trim());
        empresa.setTelefono(datos.telefono().trim());
        empresa.setEmail(datos.emailEmpresa().trim().toLowerCase(Locale.ROOT));   // puede ser el mismo que el del responsable
        empresas.save(empresa);

        Usuario admin = new Usuario(empresa, datos.nombre().trim(), email,
                passwordEncoder.encode(datos.password()), Rol.ADMIN);
        admin.setApellidos(datos.apellidos().trim());
        admin.setCargo(datos.cargo());
        admin.aceptarPrivacidad(VERSION_PRIVACIDAD);
        admin.setUltimoAcceso(LocalDateTime.now());
        usuarios.save(admin);
        empresaService.crearVersionInicial(empresa, admin);
        registro.altaEmpresa(empresa.getId(), admin.getId(), email);

        TokenService.TokenGenerado token = tokenService.generar(admin);
        return new LoginResponse(token.token(), "Bearer", token.expiraEn(), UsuarioResponse.desde(admin));
    }

    /** Texto opcional: null si viene vacío, o sin espacios a los lados. */
    private static String textoOpcional(String texto) {
        return (texto == null || texto.isBlank()) ? null : texto.trim();
    }

    /**
     * Comprueba email y contraseña y, si son correctos, devuelve un token.
     *
     * @throws CredencialesInvalidasException si el email no existe, la contraseña
     *         no coincide o el usuario está desactivado (mismo error en los tres casos)
     */
    @Transactional
    public LoginResponse login(LoginRequest peticion) {
        String email = peticion.email().trim().toLowerCase(Locale.ROOT);
        Usuario usuario = usuarios.findByEmail(email).orElse(null);

        String hash = (usuario != null) ? usuario.getPasswordHash() : HASH_FALSO;
        boolean passwordCorrecta = passwordEncoder.matches(peticion.password(), hash);

        if (usuario == null || !passwordCorrecta || !usuario.isActivo()) {
            registro.loginFallido(email);
            throw new CredencialesInvalidasException();
        }
        registro.loginCorrecto(usuario.getId(), email);
        empresaService.ponerAlDia(usuario.getEmpresa());   // aplica un cambio fiscal programado si ya ha llegado su fecha

        usuario.setUltimoAcceso(LocalDateTime.now());   // se guarda al terminar la transacción
        TokenService.TokenGenerado token = tokenService.generar(usuario);
        return new LoginResponse(token.token(), "Bearer", token.expiraEn(), UsuarioResponse.desde(usuario));
    }

    /**
     * Devuelve los datos del usuario que hace la petición (GET /api/auth/me).
     * No es de solo lectura: antes pone al día los datos vigentes de la empresa
     * (por si ha llegado la fecha de un cambio fiscal programado).
     */
    @Transactional
    public UsuarioResponse yo() {
        UsuarioActual actual = UsuarioActual.obtener();
        Usuario usuario = usuarios.findById(actual.id())
                .orElseThrow(() -> new NoEncontradoException("Usuario no encontrado"));
        empresaService.ponerAlDia(usuario.getEmpresa());
        return UsuarioResponse.desde(usuario);
    }
}
