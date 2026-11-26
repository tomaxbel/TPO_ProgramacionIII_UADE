package com.uade.logistics;

/** Una conexión del árbol de recubrimiento mínimo (no dirigida, a diferencia de {@link Arista}). */
public record ConexionSeleccionada(String centroA, String centroB, int costo) {
}
