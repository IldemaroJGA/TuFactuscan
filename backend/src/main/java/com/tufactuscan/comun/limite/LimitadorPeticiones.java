package com.tufactuscan.comun.limite;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Limitador de peticiones en memoria con el algoritmo «token bucket».
 *
 * <p>Cómo funciona: cada clave (un usuario o una IP) tiene un cubo con tantas
 * fichas como peticiones permitidas por minuto. Cada petición gasta una ficha
 * y el cubo se rellena poco a poco (por ejemplo, con 60 por minuto, una ficha
 * por segundo). Si el cubo está vacío, la petición se rechaza y se indica
 * cuántos segundos faltan para la siguiente ficha.</p>
 *
 * <p>Uso: {@code consumir("subida:u:5", 30)}. Es seguro con varios hilos.
 * Los contadores viven en memoria, así que valen para un único servidor (con
 * varios servidores habría que compartirlos, por ejemplo con Redis).</p>
 */
public class LimitadorPeticiones {

    /** Por encima de este número de claves se borran los cubos que llevan tiempo sin usarse. */
    private static final int MAX_CLAVES = 10_000;

    /** Un cubo sin uso durante este tiempo ya está lleno y se puede borrar sin perder nada. */
    private static final long INACTIVO_NANOS = 120_000_000_000L; // 2 minutos

    private static final double NANOS_POR_SEGUNDO = 1_000_000_000d;

    private final Map<String, Cubo> cubos = new ConcurrentHashMap<>();

    /** Reloj en nanosegundos; se puede sustituir en pruebas. */
    private final LongSupplier reloj;

    /** Limitador con el reloj del sistema. */
    public LimitadorPeticiones() {
        this(System::nanoTime);
    }

    /** Limitador con un reloj propio (útil en pruebas unitarias). */
    public LimitadorPeticiones(LongSupplier reloj) {
        this.reloj = reloj;
    }

    /**
     * Intenta gastar una ficha de la clave indicada.
     *
     * @param clave      quién hace la petición y de qué tipo (p. ej. {@code "publica:ip:1.2.3.4"})
     * @param porMinuto  peticiones permitidas por minuto para esa clave
     * @return si se permite la petición y, si no, cuántos segundos hay que esperar
     */
    public Resultado consumir(String clave, int porMinuto) {
        long ahora = reloj.getAsLong();
        if (cubos.size() > MAX_CLAVES) {
            limpiar(ahora);
        }
        Cubo cubo = cubos.computeIfAbsent(clave, k -> new Cubo(porMinuto, ahora));
        return cubo.consumir(porMinuto, ahora);
    }

    /** Número de claves en memoria (para pruebas y diagnóstico). */
    public int claves() {
        return cubos.size();
    }

    /** Borra los cubos que llevan más de dos minutos sin usarse. */
    private void limpiar(long ahora) {
        cubos.entrySet().removeIf(e -> ahora - e.getValue().ultimoUso() > INACTIVO_NANOS);
    }

    /**
     * Resultado de intentar una petición.
     *
     * @param permitido      {@code true} si la petición puede continuar
     * @param esperaSegundos segundos que hay que esperar si se ha rechazado (0 si se permite)
     */
    public record Resultado(boolean permitido, long esperaSegundos) {
    }

    /** Cubo de fichas de una clave. Sus métodos se sincronizan para varios hilos. */
    private static final class Cubo {

        private double fichas;
        private long ultimaRecarga;

        Cubo(int capacidad, long ahora) {
            this.fichas = capacidad;
            this.ultimaRecarga = ahora;
        }

        synchronized Resultado consumir(int capacidad, long ahora) {
            double porSegundo = capacidad / 60d;

            // Recarga las fichas ganadas desde la última vez, sin pasar de la capacidad
            double segundos = (ahora - ultimaRecarga) / NANOS_POR_SEGUNDO;
            fichas = Math.min(capacidad, fichas + segundos * porSegundo);
            ultimaRecarga = ahora;

            if (fichas >= 1) {
                fichas -= 1;
                return new Resultado(true, 0);
            }
            long espera = (long) Math.ceil((1 - fichas) / porSegundo);
            return new Resultado(false, Math.max(1, espera));
        }

        synchronized long ultimoUso() {
            return ultimaRecarga;
        }
    }
}
