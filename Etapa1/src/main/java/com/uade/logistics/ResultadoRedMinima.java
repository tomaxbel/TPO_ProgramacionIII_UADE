package com.uade.logistics;

import java.util.List;

/**
 * Resultado de calcular la red mínima de mantenimiento.
 * Si la red no se puede conectar por completo, conexiones queda vacío y costoTotal es -1.
 */
public record ResultadoRedMinima(boolean factible, List<ConexionSeleccionada> conexiones, int costoTotal,
                                  List<String> traza) {

    public static ResultadoRedMinima sinSolucion(List<String> traza) {
        return new ResultadoRedMinima(false, List.of(), -1, traza);
    }
}
