package club.persistencia;

import club.modelo.SistemaClub;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ArchivoPlano {
    private static final String CARPETA_PREDETERMINADA = "datos_seneca";
    private static final String INDICE = "indice.csv";
    private static final char SEPARADOR = ';';
    private static final String VACIO = "[]";

    private final File carpeta;

    public ArchivoPlano() {
    	this(CARPETA_PREDETERMINADA); }

    public ArchivoPlano(String carpeta) {
        if (carpeta == null || carpeta.trim().isEmpty()) throw new IllegalArgumentException("La carpeta es obligatoria.");
        this.carpeta = new File(carpeta);
    }

    public File getCarpeta() { return carpeta; }

    public boolean existeEstado() { return new File(carpeta, INDICE).isFile(); }

    public void guardarEstado(SistemaClub sistema) {
        if (sistema == null) throw new IllegalArgumentException("El estado del club es obligatorio.");
        if (!carpeta.exists() && !carpeta.mkdirs()) throw new IllegalStateException("No se pudo crear la carpeta " + carpeta.getPath());
        Map<Object, Integer> ids = new IdentityHashMap<>();
        Map<Class<?>, List<Object>> porClase = agruparPorClase(recorrer(sistema, ids));
        Map<String, List<String>> archivos = new LinkedHashMap<>();
        List<String> indice = new ArrayList<>();
        indice.add("clase;archivo;filas");
        for (Map.Entry<Class<?>, List<Object>> entrada : porClase.entrySet()) {
            String nombre = entrada.getKey().getSimpleName() + ".csv";
            if (archivos.containsKey(nombre)) throw new IllegalStateException("Dos clases comparten el nombre " + nombre);
            archivos.put(nombre, filasDe(entrada.getKey(), entrada.getValue(), ids));
            indice.add(entrada.getKey().getName() + SEPARADOR + nombre + SEPARADOR + entrada.getValue().size());
        }
        archivos.put(INDICE, indice);
        escribir(archivos);
    }

    private static List<Object> recorrer(Object raiz, Map<Object, Integer> ids) {
        List<Object> orden = new ArrayList<>();
        registrar(raiz, ids, orden);
        for (int i = 0; i < orden.size(); i++) {
            for (Field campo : campos(orden.get(i).getClass())) descubrir(leer(campo, orden.get(i)), ids, orden);
        }
        return orden;
    }

    private static Map<Class<?>, List<Object>> agruparPorClase(List<Object> objetos) {
        Map<Class<?>, List<Object>> porClase = new LinkedHashMap<>();
        for (Object objeto : objetos) porClase.computeIfAbsent(objeto.getClass(), k -> new ArrayList<>()).add(objeto);
        return porClase;
    }

    private static void registrar(Object objeto, Map<Object, Integer> ids, List<Object> orden) {
        if (ids.containsKey(objeto)) return;
        ids.put(objeto, ids.size() + 1);
        orden.add(objeto);
    }

    private static void descubrir(Object valor, Map<Object, Integer> ids, List<Object> orden) {
        if (valor instanceof Collection) {
            for (Object elemento : (Collection<?>) valor) descubrir(elemento, ids, orden);
        } else if (valor instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) valor).entrySet()) {
                descubrir(e.getKey(), ids, orden);
                descubrir(e.getValue(), ids, orden);
            }
        } else if (valor != null && esModelo(valor)) {
            registrar(valor, ids, orden);
        }
    }

    private static boolean esModelo(Object valor) {
        return !(valor instanceof Enum) && valor.getClass().getName().startsWith("club.");
    }

    private static List<String> filasDe(Class<?> clase, List<Object> objetos, Map<Object, Integer> ids) {
        List<Field> campos = campos(clase);
        StringBuilder cabecera = new StringBuilder("id");
        for (Field campo : campos) cabecera.append(SEPARADOR).append(campo.getDeclaringClass().getSimpleName()).append('.').append(campo.getName());
        List<String> filas = new ArrayList<>();
        filas.add(cabecera.toString());
        for (Object objeto : objetos) {
            StringBuilder fila = new StringBuilder().append(ids.get(objeto));
            for (Field campo : campos) fila.append(SEPARADOR).append(codificar(leer(campo, objeto), ids));
            filas.add(fila.toString());
        }
        return filas;
    }

    private void escribir(Map<String, List<String>> archivos) {
        List<File> temporales = new ArrayList<>();
        boolean terminado = false;
        try {
            for (Map.Entry<String, List<String>> archivo : archivos.entrySet()) {
                File temporal = new File(carpeta, archivo.getKey() + ".tmp");
                temporales.add(temporal);
                Files.write(temporal.toPath(), archivo.getValue(), StandardCharsets.UTF_8);
            }
            List<String> anteriores = nombresDelIndice();
            for (File temporal : temporales) {
                Path destino = new File(carpeta, temporal.getName().replaceAll("\\.tmp$", "")).toPath();
                Files.move(temporal.toPath(), destino, StandardCopyOption.REPLACE_EXISTING);
            }
            for (String viejo : anteriores) if (!archivos.containsKey(viejo)) new File(carpeta, viejo).delete();
            terminado = true;
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo guardar el estado en archivos planos: " + e.getMessage(), e);
        } finally {
            if (!terminado) for (File temporal : temporales) temporal.delete();
        }
    }

    private List<String> nombresDelIndice() throws IOException {
        List<String> nombres = new ArrayList<>();
        File indice = new File(carpeta, INDICE);
        if (!indice.isFile()) return nombres;
        List<String> lineas = Files.readAllLines(indice.toPath(), StandardCharsets.UTF_8);
        for (int i = 1; i < lineas.size(); i++) {
            String[] partes = lineas.get(i).split(String.valueOf(SEPARADOR));
            if (partes.length >= 2) nombres.add(partes[1]);
        }
        return nombres;
    }

    private static String codificar(Object valor, Map<Object, Integer> ids) {
        if (valor == null) return "";
        if (valor instanceof Collection) {
            Collection<?> coleccion = (Collection<?>) valor;
            if (coleccion.isEmpty()) return VACIO;
            List<String> partes = new ArrayList<>();
            for (Object elemento : coleccion) partes.add(elemento(elemento, ids));
            return String.join("|", partes);
        }
        if (valor instanceof Map) {
            Map<?, ?> mapa = (Map<?, ?>) valor;
            if (mapa.isEmpty()) return VACIO;
            List<String> partes = new ArrayList<>();
            for (Map.Entry<?, ?> e : mapa.entrySet()) partes.add(elemento(e.getKey(), ids) + "=" + elemento(e.getValue(), ids));
            return String.join("|", partes);
        }
        return elemento(valor, ids);
    }

    private static String elemento(Object valor, Map<Object, Integer> ids) {
        if (valor == null) return "";
        if (esModelo(valor)) return "@" + ids.get(valor);
        if (valor instanceof Enum) return escapar(((Enum<?>) valor).name());
        if (valor instanceof String || valor instanceof Number || valor instanceof Boolean || valor instanceof Character
                || valor instanceof LocalDate || valor instanceof LocalDateTime || valor instanceof LocalTime) {
            return escapar(valor.toString());
        }
        throw new IllegalStateException("Tipo no soportado en el archivo plano: " + valor.getClass().getName());
    }

    private record Fila(String archivo, int linea, Object objeto, List<String> cabecera, List<String> celdas) {
        String donde() { return archivo + ", línea " + linea; }
    }

    public SistemaClub cargarEstado() {
        if (!existeEstado()) throw new IllegalStateException("No hay estado guardado en " + carpeta.getPath());
        Map<Integer, Object> objetos = new HashMap<>();
        List<Fila> filas = new ArrayList<>();
        String donde = INDICE;
        try {
            List<String> indice = leerLineas(INDICE);
            for (int i = 1; i < indice.size(); i++) {
                if (indice.get(i).trim().isEmpty()) continue;
                donde = INDICE + ", línea " + (i + 1);
                String[] partes = indice.get(i).split(String.valueOf(SEPARADOR));
                if (partes.length < 3) throw new IllegalStateException("Línea incompleta en " + donde + ".");
                Class<?> clase = Class.forName(partes[0]);
                int esperadas = Integer.parseInt(partes[2].trim());
                donde = partes[1];
                filas.addAll(leerArchivo(clase, partes[1], esperadas, objetos));
            }
            for (Fila fila : filas) {
                donde = fila.donde();
                asignar(fila, objetos);
            }
            for (Object objeto : objetos.values()) completarColecciones(objeto);
        } catch (IllegalStateException e) {
            throw e;
        } catch (IOException | ClassNotFoundException | RuntimeException e) {
            throw new IllegalStateException("Datos dañados o ilegibles en " + donde + ": " + e.getMessage(), e);
        }
        for (Object objeto : objetos.values()) if (objeto instanceof SistemaClub) return (SistemaClub) objeto;
        throw new IllegalStateException("Los archivos no contienen el estado del club (falta SistemaClub.csv).");
    }

    private List<String> leerLineas(String nombre) throws IOException {
        File archivo = new File(carpeta, nombre);
        if (!archivo.isFile()) throw new IllegalStateException("Falta el archivo " + nombre);
        List<String> lineas = Files.readAllLines(archivo.toPath(), StandardCharsets.UTF_8);
        if (lineas.isEmpty()) throw new IllegalStateException("El archivo " + nombre + " está vacío.");
        return lineas;
    }

    private List<Fila> leerArchivo(Class<?> clase, String nombre, int esperadas, Map<Integer, Object> objetos) throws IOException {
        List<String> lineas = leerLineas(nombre);
        List<String> cabecera = partir(lineas.get(0), SEPARADOR);
        List<Fila> filas = new ArrayList<>();
        for (int i = 1; i < lineas.size(); i++) {
            if (lineas.get(i).isEmpty()) continue;
            Fila fila = new Fila(nombre, i + 1, crearVacio(clase), cabecera, partir(lineas.get(i), SEPARADOR));
            if (fila.celdas().size() != cabecera.size())
                throw new IllegalStateException("Fila inválida en " + fila.donde() + ": tiene " + fila.celdas().size() + " columnas y se esperaban " + cabecera.size() + ".");
            objetos.put(Integer.valueOf(fila.celdas().get(0)), fila.objeto());
            filas.add(fila);
        }
        if (filas.size() != esperadas)
            throw new IllegalStateException("El archivo " + nombre + " está incompleto: el índice indica " + esperadas + " filas y tiene " + filas.size() + ".");
        return filas;
    }

    private static void asignar(Fila fila, Map<Integer, Object> objetos) {
        Map<String, Field> porNombre = new HashMap<>();
        for (Field campo : campos(fila.objeto().getClass())) porNombre.put(campo.getDeclaringClass().getSimpleName() + "." + campo.getName(), campo);
        for (int k = 1; k < fila.cabecera().size(); k++) {
            Field campo = porNombre.get(fila.cabecera().get(k));
            if (campo == null) continue;
            Object valor;
            try {
                valor = decodificar(campo.getType(), fila.celdas().get(k), objetos);
            } catch (IllegalStateException e) {
                throw new IllegalStateException("Dato inválido en " + fila.donde() + ": " + e.getMessage(), e);
            }
            if (valor != null || !campo.getType().isPrimitive()) escribirCampo(campo, fila.objeto(), valor);
        }
    }

    private static void completarColecciones(Object objeto) {
        for (Field campo : campos(objeto.getClass())) {
            if (leer(campo, objeto) != null) continue;
            Class<?> tipo = campo.getType();
            if (tipo.isAssignableFrom(ArrayList.class)) escribirCampo(campo, objeto, new ArrayList<>());
            else if (tipo.isAssignableFrom(LinkedHashSet.class)) escribirCampo(campo, objeto, new LinkedHashSet<>());
            else if (tipo.isAssignableFrom(HashMap.class)) escribirCampo(campo, objeto, new HashMap<>());
        }
    }

    private static Object decodificar(Class<?> tipo, String celda, Map<Integer, Object> objetos) {
        if (celda.isEmpty()) return null;
        if (Collection.class.isAssignableFrom(tipo)) return decodificarColeccion(tipo, celda, objetos);
        if (Map.class.isAssignableFrom(tipo)) return decodificarMapa(celda, objetos);
        Object simple = valorSimple(tipo, desescapar(celda));
        return simple != null ? simple : valorDe(celda, objetos);
    }

    private static Collection<Object> decodificarColeccion(Class<?> tipo, String celda, Map<Integer, Object> objetos) {
        Collection<Object> coleccion = Set.class.isAssignableFrom(tipo) ? new LinkedHashSet<>() : new ArrayList<>();
        if (!celda.equals(VACIO)) for (String parte : partir(celda, '|')) coleccion.add(valorDe(parte, objetos));
        return coleccion;
    }

    private static Map<Object, Object> decodificarMapa(String celda, Map<Integer, Object> objetos) {
        Map<Object, Object> mapa = new LinkedHashMap<>();
        if (!celda.equals(VACIO)) {
            for (String par : partir(celda, '|')) {
                List<String> clave = partir(par, '=');
                mapa.put(valorDe(clave.get(0), objetos), valorDe(clave.get(1), objetos));
            }
        }
        return mapa;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static Object valorSimple(Class<?> tipo, String texto) {
        if (tipo == String.class) return texto;
        if (tipo == int.class || tipo == Integer.class) return Integer.valueOf(texto);
        if (tipo == long.class || tipo == Long.class) return Long.valueOf(texto);
        if (tipo == double.class || tipo == Double.class) return Double.valueOf(texto);
        if (tipo == float.class || tipo == Float.class) return Float.valueOf(texto);
        if (tipo == short.class || tipo == Short.class) return Short.valueOf(texto);
        if (tipo == byte.class || tipo == Byte.class) return Byte.valueOf(texto);
        if (tipo == boolean.class || tipo == Boolean.class) return Boolean.valueOf(texto);
        if (tipo == char.class || tipo == Character.class) return Character.valueOf(texto.charAt(0));
        if (tipo == LocalDate.class) return LocalDate.parse(texto);
        if (tipo == LocalDateTime.class) return LocalDateTime.parse(texto);
        if (tipo == LocalTime.class) return LocalTime.parse(texto);
        if (tipo.isEnum()) return Enum.valueOf((Class<Enum>) tipo, texto);
        return null;
    }

    private static Object valorDe(String texto, Map<Integer, Object> objetos) {
        if (texto.isEmpty()) return null;
        if (texto.charAt(0) != '@') return desescapar(texto);
        Object objeto = objetos.get(Integer.valueOf(texto.substring(1)));
        if (objeto == null) throw new IllegalStateException("Referencia sin objeto: " + texto);
        return objeto;
    }

    private static List<Field> campos(Class<?> clase) {
        List<Class<?>> jerarquia = new ArrayList<>();
        for (Class<?> k = clase; k != null && k != Object.class; k = k.getSuperclass()) jerarquia.add(0, k);
        List<Field> campos = new ArrayList<>();
        for (Class<?> k : jerarquia) {
            for (Field campo : k.getDeclaredFields()) {
                int modificadores = campo.getModifiers();
                if (Modifier.isStatic(modificadores) || Modifier.isTransient(modificadores) || campo.isSynthetic()) continue;
                campo.setAccessible(true);
                campos.add(campo);
            }
        }
        return campos;
    }

    private static Object leer(Field campo, Object objeto) {
        try {
            return campo.get(objeto);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("No se pudo leer " + campo.getName(), e);
        }
    }

    private static void escribirCampo(Field campo, Object objeto, Object valor) {
        try {
            campo.set(objeto, valor);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("No se pudo asignar " + campo.getName(), e);
        }
    }

    private static Object crearVacio(Class<?> clase) {
        try {
            Field campo = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
            campo.setAccessible(true);
            Object unsafe = campo.get(null);
            Method metodo = unsafe.getClass().getMethod("allocateInstance", Class.class);
            return metodo.invoke(unsafe, clase);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo crear una instancia de " + clase.getName(), e);
        }
    }

    private static String escapar(String texto) {
        if (texto.isEmpty()) return "\\e";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (c == '\\' || c == ';' || c == '|' || c == '=' || ((c == '@' || c == '[') && i == 0)) sb.append('\\').append(c);
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else sb.append(c);
        }
        return sb.toString();
    }

    private static String desescapar(String texto) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (c != '\\' || i + 1 >= texto.length()) {
                sb.append(c);
                continue;
            }
            char siguiente = texto.charAt(++i);
            if (siguiente == 'n') sb.append('\n');
            else if (siguiente == 'r') sb.append('\r');
            else if (siguiente != 'e') sb.append(siguiente);
        }
        return sb.toString();
    }

    private static List<String> partir(String texto, char separador) {
        List<String> partes = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (c == '\\' && i + 1 < texto.length()) actual.append(c).append(texto.charAt(++i));
            else if (c == separador) {
                partes.add(actual.toString());
                actual.setLength(0);
            } else actual.append(c);
        }
        partes.add(actual.toString());
        return partes;
    }
}
