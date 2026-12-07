package com.tufactuscan.empresa;

import com.tufactuscan.usuario.Usuario;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Entidad EMPRESA_DATOS_FISCALES: una versión de los datos fiscales de una empresa.
 *
 * <p>Uso: cada cambio de razón social, forma jurídica o domicilio fiscal crea
 * una versión nueva con la fecha desde la que vale ({@code validoDesde}). Las
 * versiones no se modifican ni se borran: son el historial. La app compara cada
 * factura recibida con la versión vigente en su fecha de emisión, así un cambio
 * de domicilio no hace saltar avisos en las facturas antiguas.</p>
 *
 * <p>El NIF no forma parte de la versión: no cambia nunca (si cambia, es otra
 * empresa y se registra de nuevo).</p>
 *
 * <p>Tabla: {@code empresa_datos_fiscales} (ver database/01_schema.sql).</p>
 */
@Entity
@Table(name = "empresa_datos_fiscales")
public class EmpresaDatosFiscales {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Empresa a la que pertenece la versión. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    /** Razón social en esta versión. */
    @Column(nullable = false, length = 150)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(name = "forma_juridica")
    private FormaJuridica formaJuridica;

    /** Domicilio fiscal: calle y número. */
    @Column(length = 255)
    private String direccion;

    @Column(name = "codigo_postal", length = 5)
    private String codigoPostal;

    @Column(length = 100)
    private String municipio;

    @Column(length = 100)
    private String provincia;

    /** Las facturas con fecha igual o posterior se comprueban con esta versión. */
    @Column(name = "valido_desde", nullable = false)
    private LocalDate validoDesde;

    /** Motivo del cambio («Alta de la empresa» en la primera versión). */
    @Column(nullable = false, length = 255)
    private String motivo;

    /** Usuario que hizo el cambio; null en las versiones creadas automáticamente. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    /** Constructor vacío obligatorio para JPA. */
    protected EmpresaDatosFiscales() {
    }

    /** Crea una versión con los datos indicados. */
    public EmpresaDatosFiscales(Empresa empresa, String nombre, FormaJuridica formaJuridica,
                                String direccion, String codigoPostal, String municipio, String provincia,
                                LocalDate validoDesde, String motivo, Usuario usuario) {
        this.empresa = empresa;
        this.nombre = nombre;
        this.formaJuridica = formaJuridica;
        this.direccion = direccion;
        this.codigoPostal = codigoPostal;
        this.municipio = municipio;
        this.provincia = provincia;
        this.validoDesde = validoDesde;
        this.motivo = motivo;
        this.usuario = usuario;
    }

    /**
     * Crea una versión copiando los datos fiscales actuales de la empresa.
     * Se usa para la versión 1 (alta de la empresa).
     */
    public static EmpresaDatosFiscales copiaDe(Empresa e, LocalDate validoDesde, String motivo, Usuario usuario) {
        return new EmpresaDatosFiscales(e, e.getNombre(), e.getFormaJuridica(), e.getDireccion(),
                e.getCodigoPostal(), e.getMunicipio(), e.getProvincia(), validoDesde, motivo, usuario);
    }

    /** Rellena la fecha de creación justo antes de insertar en la base de datos. */
    @PrePersist
    void alCrear() {
        this.creadoEn = LocalDateTime.now();
    }

    /**
     * Indica si esta versión tiene exactamente los mismos datos fiscales que
     * otra (sin mirar fecha, motivo ni usuario). Sirve para rechazar un
     * "cambio" que no cambia nada.
     */
    public boolean mismosDatosQue(EmpresaDatosFiscales otra) {
        return Objects.equals(nombre, otra.nombre)
                && formaJuridica == otra.formaJuridica
                && Objects.equals(direccion, otra.direccion)
                && Objects.equals(codigoPostal, otra.codigoPostal)
                && Objects.equals(municipio, otra.municipio)
                && Objects.equals(provincia, otra.provincia);
    }

    /** Copia los datos de esta versión a la empresa (pasan a ser los vigentes). */
    public void aplicarA(Empresa e) {
        e.setNombre(nombre);
        e.setFormaJuridica(formaJuridica);
        e.setDireccion(direccion);
        e.setCodigoPostal(codigoPostal);
        e.setMunicipio(municipio);
        e.setProvincia(provincia);
    }

    /** Indica si la empresa ya tiene estos datos (no hace falta aplicarlos). */
    public boolean coincideCon(Empresa e) {
        return Objects.equals(nombre, e.getNombre())
                && formaJuridica == e.getFormaJuridica()
                && Objects.equals(direccion, e.getDireccion())
                && Objects.equals(codigoPostal, e.getCodigoPostal())
                && Objects.equals(municipio, e.getMunicipio())
                && Objects.equals(provincia, e.getProvincia());
    }

    // ----- Getters -----

    public Long getId() { return id; }
    public Empresa getEmpresa() { return empresa; }
    public String getNombre() { return nombre; }
    public FormaJuridica getFormaJuridica() { return formaJuridica; }
    public String getDireccion() { return direccion; }
    public String getCodigoPostal() { return codigoPostal; }
    public String getMunicipio() { return municipio; }
    public String getProvincia() { return provincia; }
    public LocalDate getValidoDesde() { return validoDesde; }
    public String getMotivo() { return motivo; }
    public Usuario getUsuario() { return usuario; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
}
