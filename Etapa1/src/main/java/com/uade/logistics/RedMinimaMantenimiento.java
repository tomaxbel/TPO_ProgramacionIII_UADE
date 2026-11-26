package com.uade.logistics;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mejora funcional: diseño de la red mínima de mantenimiento.
 *
 * Problema: de todas las conexiones viales habilitadas, encontrar el
 * subconjunto de menor costo total que mantenga conectados entre sí a todos
 * los depósitos y centros (sin importar el sentido de circulación). Sirve
 * para decidir qué conexiones priorizar mantener o reparar con presupuesto
 * limitado, sin perder la conectividad de la red.
 *
 * Es un problema distinto al de F2/A1 (camino más corto entre dos puntos
 * puntuales): acá se busca conectar TODOS los nodos al menor costo total,
 * sin importar cuántos saltos tenga cada conexión individual.
 *
 * Estrategia: Greedy — árbol de recubrimiento mínimo mediante el algoritmo
 * de Kruskal:
 * - Candidatos: todas las conexiones habilitadas de la red (sin repetir).
 * - Selección: siempre se evalúa primero la conexión de menor costo.
 * - Factibilidad: que sus dos extremos NO estén ya en la misma componente
 *   (evita ciclos); se verifica con una estructura Union-Find.
 * - Solución: haberse quedado con (cantidadVertices - 1) conexiones.
 * - Objetivo: minimizar el costo total de las conexiones elegidas.
 * Se eligió Kruskal por sobre Prim porque ordena las conexiones una sola vez
 * y las evalúa con Union-Find, lo cual resulta más directo de razonar
 * cuando la red es dispersa (pocas conexiones respecto a la cantidad de
 * centros), que es el caso típico de una red vial.
 *
 * Nota de modelado: {@link RedVial} es un grafo dirigido (una conexión
 * puede tener un único sentido habilitado), pero el árbol de recubrimiento
 * mínimo es un concepto de grafos NO dirigidos. Para esta funcionalidad,
 * dos centros se consideran conectables si existe al menos una conexión
 * habilitada entre ellos en cualquier sentido, con costo igual al menor
 * tiempo encontrado entre ambos sentidos (si existen los dos).
 *
 * Alternativas descartadas: Dijkstra y Floyd-Warshall resuelven "camino más
 * corto", no "conjunto de conexiones que conecte a todos al menor costo
 * total", por lo que no aplican aquí. Probar todos los árboles de
 * recubrimiento posibles por fuerza bruta tampoco es viable: su cantidad
 * crece exponencialmente con la cantidad de vértices (n^(n-2) árboles
 * posibles para un grafo completo de n vértices, fórmula de Cayley).
 *
 * Complejidad: sea V la cantidad de vértices y E la cantidad de conexiones
 * candidatas (deduplicadas). Ordenar las conexiones con merge sort propio
 * cuesta O(E log E); recorrerlas evaluando Union-Find con compresión de
 * camino cuesta O(E · α(V)), prácticamente O(E). Total: O(E log E).
 */
public class RedMinimaMantenimiento {

    private final RedVial red;

    public RedMinimaMantenimiento(RedVial red) {
        this.red = red;
    }

    public ResultadoRedMinima calcular() {
        List<String> traza = new ArrayList<>();
        List<String> vertices = red.getVertices();
        int n = vertices.size();

        if (n == 0) {
            traza.add("La red no tiene vértices.");
            return ResultadoRedMinima.sinSolucion(traza);
        }
        if (n == 1) {
            traza.add("Un único vértice ya está trivialmente conectado, sin conexiones a agregar.");
            return new ResultadoRedMinima(true, List.of(), 0, traza);
        }

        Map<String, Integer> indice = new HashMap<>();
        for (int i = 0; i < n; i++) {
            indice.put(vertices.get(i), i);
        }

        ConexionSeleccionada[] candidatas = candidatasSinRepetir(vertices);
        candidatas = mergeSort(candidatas);

        int[] padre = new int[n];
        int[] tamano = new int[n];
        for (int i = 0; i < n; i++) {
            padre[i] = i;
            tamano[i] = 1;
        }

        List<ConexionSeleccionada> seleccionadas = new ArrayList<>();
        int costoTotal = 0;

        for (ConexionSeleccionada candidata : candidatas) {
            int a = indice.get(candidata.centroA());
            int b = indice.get(candidata.centroB());
            int raizA = encontrar(padre, a);
            int raizB = encontrar(padre, b);

            if (raizA == raizB) {
                traza.add("Descartada " + candidata.centroA() + " - " + candidata.centroB() + " (costo "
                        + candidata.costo() + "): ambos extremos ya están en la misma componente (formaría un ciclo).");
                continue;
            }

            unir(padre, tamano, raizA, raizB);
            seleccionadas.add(candidata);
            costoTotal += candidata.costo();
            traza.add("Agregada " + candidata.centroA() + " - " + candidata.centroB() + " (costo "
                    + candidata.costo() + "): conecta dos componentes distintas.");

            if (seleccionadas.size() == n - 1) {
                break;
            }
        }

        if (seleccionadas.size() != n - 1) {
            traza.add("La red no se puede conectar por completo: quedan componentes aisladas entre sí.");
            return ResultadoRedMinima.sinSolucion(traza);
        }

        return new ResultadoRedMinima(true, List.copyOf(seleccionadas), costoTotal, traza);
    }

    // ---- Construcción de candidatas (deduplicadas, sin importar sentido) ----

    private ConexionSeleccionada[] candidatasSinRepetir(List<String> vertices) {
        Map<String, ConexionSeleccionada> candidatas = new HashMap<>();
        for (String origen : vertices) {
            for (Arista arista : red.adyacentes(origen)) {
                if (!arista.isHabilitada()) {
                    continue;
                }
                String destino = arista.getDestino();
                String clave = origen.compareTo(destino) <= 0 ? origen + "~" + destino : destino + "~" + origen;
                ConexionSeleccionada existente = candidatas.get(clave);
                if (existente == null || arista.getTiempo() < existente.costo()) {
                    candidatas.put(clave, new ConexionSeleccionada(origen, destino, arista.getTiempo()));
                }
            }
        }
        return candidatas.values().toArray(new ConexionSeleccionada[0]);
    }

    // ---- Greedy: Union-Find con compresión de camino y unión por tamaño ----

    private static int encontrar(int[] padre, int x) {
        if (padre[x] != x) {
            padre[x] = encontrar(padre, padre[x]);
        }
        return padre[x];
    }

    private static void unir(int[] padre, int[] tamano, int raizA, int raizB) {
        if (tamano[raizA] < tamano[raizB]) {
            int tmp = raizA;
            raizA = raizB;
            raizB = tmp;
        }
        padre[raizB] = raizA;
        tamano[raizA] += tamano[raizB];
    }

    // ---- Divide y Conquista: merge sort propio de las conexiones por costo ----

    private static ConexionSeleccionada[] mergeSort(ConexionSeleccionada[] arr) {
        if (arr.length <= 1) {
            return arr;
        }
        int medio = arr.length / 2;
        ConexionSeleccionada[] izquierda = new ConexionSeleccionada[medio];
        ConexionSeleccionada[] derecha = new ConexionSeleccionada[arr.length - medio];
        System.arraycopy(arr, 0, izquierda, 0, medio);
        System.arraycopy(arr, medio, derecha, 0, arr.length - medio);

        izquierda = mergeSort(izquierda);
        derecha = mergeSort(derecha);

        return merge(izquierda, derecha);
    }

    private static ConexionSeleccionada[] merge(ConexionSeleccionada[] izquierda, ConexionSeleccionada[] derecha) {
        ConexionSeleccionada[] resultado = new ConexionSeleccionada[izquierda.length + derecha.length];
        int i = 0, j = 0, k = 0;
        while (i < izquierda.length && j < derecha.length) {
            if (izquierda[i].costo() <= derecha[j].costo()) {
                resultado[k++] = izquierda[i++];
            } else {
                resultado[k++] = derecha[j++];
            }
        }
        while (i < izquierda.length) {
            resultado[k++] = izquierda[i++];
        }
        while (j < derecha.length) {
            resultado[k++] = derecha[j++];
        }
        return resultado;
    }
}
