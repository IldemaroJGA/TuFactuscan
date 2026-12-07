package com.tufactuscan.empresa;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Entidad EMPRESA: cada cliente de TuFactuScan (autónomo o pyme).
 *
 * <p>Uso: es la raíz de los datos. Usuarios, proveedores y documentos
 * pertenecen siempre a una empresa, y la API filtra todo por ella para que
 * una empresa nunca vea los datos de otra (requisito RNF03).</p>
 *
 * <p>Tabla: {@code empresa} (ver database/01_schema.sql).</p>
 */
@Entity
@Table(name = "empresa")
public class Empresa {

    /** Clave primaria autoincremental. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Razón social (nombre legal de la empresa o del autónomo). */
    @Column(nullable = false, length = 150)
    private String nombre;

    /** Nombre por el que se conoce a la empresa (opcional). Si existe, la app lo muestra en lugar de la razón social. */
    @Column(name = "nombre_comercial", length = 150)
    private String nombreComercial;

    /** NIF/CIF de la empresa; único en todo el sistema. */
    /** Tipo de empresa (autónomo, S.L., S.A.). Obligatorio en el registro; null en las empresas anteriores. */
    @Enumerated(EnumType.STRING)
    @Column(name = "forma_juridica")
    private FormaJuridica formaJuridica;

    @Column(nullable = false, length = 15, unique = true)
    private String nif;

    @Column(length = 150)
    private String email;

    @Column(length = 20)
    private String telefono;

    /** Calle y número del domicilio fiscal. */
    @Column(length = 255)
    private String direccion;

    @Column(name = "codigo_postal", length = 5)
    private String codigoPostal;

    @Column(length = 100)
    private String municipio;

    @Column(length = 100)
    private String provincia;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    /** Constructor vacío obligatorio para JPA. */
    protected Empresa() {
    }

    /** Crea una empresa con los datos mínimos. */
    public Empresa(String nombre, String nif) {
        this.nombre = nombre;
        this.nif = nif;
    }

    /** Rellena la fecha de creación justo antes de insertar en la base de datos. */
    @PrePersist
    void alCrear() {
        this.creadoEn = LocalDateTime.now();
    }

    // ----- Getters y setters -----

    public Long getId() { return id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public FormaJuridica getFormaJuridica() { return formaJuridica; }
    public void setFormaJuridica(FormaJuridica formaJuridica) { this.formaJuridica = formaJuridica; }

    public String getNif() { return nif; }
    public void setNif(String nif) { this.nif = nif; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }

    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }

    public String getNombreComercial() { return nombreComercial; }
    public void setNombreComercial(String nombreComercial) { this.nombreComercial = nombreComercial; }

    public String getCodigoPostal() { return codigoPostal; }
    public void setCodigoPostal(String codigoPostal) { this.codigoPostal = codigoPostal; }

    public String getMunicipio() { return municipio; }
    public void setMunicipio(String municipio) { this.municipio = municipio; }

    public String getProvincia() { return provincia; }
    public void setProvincia(String provincia) { this.provincia = provincia; }

    public LocalDateTime getCreadoEn() { return creadoEn; }
}
