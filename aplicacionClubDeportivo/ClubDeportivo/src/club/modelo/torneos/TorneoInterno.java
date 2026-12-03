package club.modelo.torneos;


import club.modelo.Reloj;
import club.modelo.administracion.Turno;
import club.modelo.deportesconjunto.Categoria;
import club.modelo.deportesconjunto.DeporteConjunto;
import club.modelo.deportesconjunto.Equipo;
import club.modelo.deportesconjunto.InscripcionEquipo;
import club.modelo.deportesindividuales.DisciplinaIndividual;
import club.modelo.deportesindividuales.InscripcionDisciplina;
import club.modelo.usuarios.Empleado;
import club.modelo.usuarios.Socio;
import club.modelo.usuarios.Usuario;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Torneo interno del club. Los cupos cuentan inscripciones (una pareja o equipo ocupa un cupo).
 * Las cuotas son un registro contable; el proceso de pago no se modela. En el torneo competitivo,
 * el premio registrado para el ganador elegible es el total de las cuotas de inscripción.
 */
public class TorneoInterno implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    private String nombre;
    private TipoTorneo tipo;
    private ModalidadTorneo modalidad;
    private DeporteConjunto deporte;
    private Categoria categoria;
    private DisciplinaIndividual disciplina;
    private String nivel;
    private int cupoMaximo;
    private LocalDate fechaEvento;
    private double valorInscripcion;
    private double valorBono;
    private EstadoTorneo estado = EstadoTorneo.INSCRIPCIONES_ABIERTAS;
    private List<InscripcionTorneo> inscripciones = new ArrayList<>();
    private List<EncuentroTorneo> encuentros = new ArrayList<>();

    public TorneoInterno(String nombre, TipoTorneo tipo, DeporteConjunto deporte, Categoria categoria,
            int cupoMaximo, LocalDate fechaEvento, double valorInscripcion, double valorBono) {
        validarNombreTipoCupo(nombre, tipo, cupoMaximo, fechaEvento);
        if (deporte == null || categoria == null) throw new IllegalArgumentException("El deporte y la categoría son obligatorios.");
        if (tipo == TipoTorneo.RECREATIVO && valorBono <= 0) throw new IllegalArgumentException("El valor del bono recreativo debe ser positivo.");
        if (tipo == TipoTorneo.COMPETITIVO && valorInscripcion <= 0) throw new IllegalArgumentException("La inscripción competitiva debe tener una tarifa positiva.");
        if (valorInscripcion < 0 || valorBono < 0) throw new IllegalArgumentException("Los valores no pueden ser negativos.");
        this.nombre = nombre.trim();
        this.tipo = tipo;
        this.modalidad = ModalidadTorneo.CONJUNTO;
        this.deporte = deporte;
        this.categoria = categoria;
        this.cupoMaximo = cupoMaximo;
        this.fechaEvento = fechaEvento;
        this.valorInscripcion = tipo == TipoTorneo.COMPETITIVO ? valorInscripcion : 0;
        this.valorBono = tipo == TipoTorneo.RECREATIVO ? valorBono : 0;
    }

    public TorneoInterno(String nombre, TipoTorneo tipo, DisciplinaIndividual disciplina, String nivel,
            boolean dobles, int cupoMaximo, LocalDate fechaEvento, double valorInscripcion, double valorBono) {
        validarNombreTipoCupo(nombre, tipo, cupoMaximo, fechaEvento);
        if (disciplina == null) throw new IllegalArgumentException("La disciplina es obligatoria.");
        if (nivel == null || !java.util.Arrays.asList("Principiante", "Intermedio", "Avanzado").contains(nivel.trim()))
            throw new IllegalArgumentException("El nivel debe ser Principiante, Intermedio o Avanzado.");
        if (tipo == TipoTorneo.RECREATIVO && valorBono <= 0) throw new IllegalArgumentException("El valor del bono recreativo debe ser positivo.");
        if (tipo == TipoTorneo.COMPETITIVO && valorInscripcion <= 0) throw new IllegalArgumentException("La inscripción competitiva debe tener una tarifa positiva.");
        if (valorInscripcion < 0 || valorBono < 0) throw new IllegalArgumentException("Los valores no pueden ser negativos.");
        this.nombre = nombre.trim();
        this.tipo = tipo;
        this.modalidad = dobles ? ModalidadTorneo.DOBLES : ModalidadTorneo.INDIVIDUAL;
        this.disciplina = disciplina;
        this.nivel = nivel.trim();
        this.cupoMaximo = cupoMaximo;
        this.fechaEvento = fechaEvento;
        this.valorInscripcion = tipo == TipoTorneo.COMPETITIVO ? valorInscripcion : 0;
        this.valorBono = tipo == TipoTorneo.RECREATIVO ? valorBono : 0;
    }

    private static void validarNombreTipoCupo(String nombre, TipoTorneo tipo, int cupo, LocalDate fecha) {
        if (nombre == null || nombre.trim().isEmpty() || tipo == null || fecha == null)
            throw new IllegalArgumentException("El nombre, el tipo y la fecha del torneo son obligatorios.");
        if (cupo < 2) throw new IllegalArgumentException("El torneo debe admitir al menos dos participantes.");
    }

    private void validarInscripcionesAbiertas() {
        if (estado != EstadoTorneo.INSCRIPCIONES_ABIERTAS)
            throw new IllegalStateException("Las inscripciones ya están cerradas.");
    }

    public InscripcionTorneo inscribirSocio(Socio socio, Socio pareja) {
        validarInscripcionesAbiertas();
        validarModalidadIndividual();
        if (socio == null) throw new IllegalArgumentException("El socio es obligatorio.");
        if (modalidad == ModalidadTorneo.DOBLES && pareja == null) throw new IllegalArgumentException("El torneo de dobles requiere una pareja.");
        if (modalidad == ModalidadTorneo.INDIVIDUAL && pareja != null) throw new IllegalArgumentException("Este torneo no es de dobles.");
        List<Usuario> usuarios = new ArrayList<>();
        usuarios.add(socio);
        if (pareja != null) {
            if (pareja == socio) throw new IllegalArgumentException("La pareja debe ser una persona distinta.");
            usuarios.add(pareja);
        }
        validarPersonasNoInscritas(usuarios);
        int puntaje = 0;
        for (Socio integrante : new Socio[] { socio, pareja }) {
            if (integrante == null) continue;
            InscripcionDisciplina academia = integrante.inscripcionEn(disciplina);
            if (academia != null && academia.isActiva()) {
                if (!nivel.equalsIgnoreCase(academia.getNivel())) throw new IllegalArgumentException(integrante.getNombre() + " no pertenece al nivel " + nivel + ".");
                puntaje += academia.getRanking();
            }
        }
        if (usuarios.size() > 1) puntaje /= usuarios.size();
        String nombreParticipante = pareja == null ? socio.getNombre() : socio.getNombre() + " / " + pareja.getNombre();
        return agregarInscripcion(nombreParticipante, "Club Deportivo Séneca", null, usuarios, null, puntaje, false);
    }

    public InscripcionTorneo inscribirEmpleado(Empleado empleado, Socio pareja) {
        validarInscripcionesAbiertas();
        validarModalidadIndividual();
        if (empleado == null) throw new IllegalArgumentException("El empleado es obligatorio.");
        if (modalidad == ModalidadTorneo.DOBLES && pareja == null) throw new IllegalArgumentException("El torneo de dobles requiere una pareja.");
        if (modalidad == ModalidadTorneo.INDIVIDUAL && pareja != null) throw new IllegalArgumentException("Este torneo no es de dobles.");
        for (Turno turno : empleado.getTurnos())
            if (turno.getDia() == fechaEvento.getDayOfWeek())
                throw new IllegalStateException("El empleado tiene turno el día del torneo y no puede inscribirse.");
        List<Usuario> usuarios = new ArrayList<>();
        usuarios.add(empleado);
        if (pareja != null) {
            if (pareja == null) throw new IllegalArgumentException("La pareja es obligatoria.");
            InscripcionDisciplina academia = pareja.inscripcionEn(disciplina);
            if (academia != null && academia.isActiva() && !nivel.equalsIgnoreCase(academia.getNivel()))
                throw new IllegalArgumentException(pareja.getNombre() + " no pertenece al nivel " + nivel + ".");
            usuarios.add(pareja);
        }
        validarPersonasNoInscritas(usuarios);
        int puntaje = 0;
        for (Usuario usuario : usuarios) if (usuario instanceof Socio) {
            InscripcionDisciplina academia = ((Socio) usuario).inscripcionEn(disciplina);
            if (academia != null && academia.isActiva()) puntaje += academia.getRanking();
        }
        if (usuarios.size() > 1) puntaje /= usuarios.size();
        String nombreParticipante = pareja == null ? empleado.getNombre() : empleado.getNombre() + " / " + pareja.getNombre();
        return agregarInscripcion(nombreParticipante, "Empleado", null, usuarios, null, puntaje, pareja == null);
    }

    /** Inscribe jugadores universitarios o externos; el administrador registra el puntaje conocido para priorizar cupos. */
    public InscripcionTorneo inscribirExternos(String nombre, String afiliacion, List<String> nombresIntegrantes, int puntaje) {
        validarInscripcionesAbiertas();
        if (nombre == null || nombre.trim().isEmpty()) throw new IllegalArgumentException("El nombre del participante es obligatorio.");
        if (afiliacion == null || afiliacion.trim().isEmpty()) throw new IllegalArgumentException("La afiliación es obligatoria.");
        if (nombresIntegrantes == null || puntaje < 0) throw new IllegalArgumentException("Los integrantes y el puntaje son obligatorios.");
        for (InscripcionTorneo existente : inscripciones)
            if (existente.getEstado() != EstadoInscripcionTorneo.RETIRADA && existente.getNombre().equalsIgnoreCase(nombre.trim()))
                throw new IllegalArgumentException("Ya existe una inscripción con ese nombre en el torneo.");
        List<String> limpios = new ArrayList<>();
        for (String integrante : nombresIntegrantes) {
            if (integrante == null || integrante.trim().isEmpty()) throw new IllegalArgumentException("El nombre de cada integrante es obligatorio.");
            limpios.add(integrante.trim());
        }
        if (modalidad == ModalidadTorneo.CONJUNTO) {
            if (limpios.size() < deporte.getMinJugadores())
                throw new IllegalArgumentException("El equipo debe tener por lo menos " + deporte.getMinJugadores() + " jugadores.");
        } else {
            int esperado = modalidad == ModalidadTorneo.DOBLES ? 2 : 1;
            if (limpios.size() != esperado) throw new IllegalArgumentException("Se requieren " + esperado + " integrante(s) para esta modalidad.");
        }
        validarAfiliadosNoDuplicados(limpios);
        return agregarInscripcion(nombre, afiliacion, null, null, limpios, puntaje, false);
    }

    public InscripcionTorneo inscribirEquipo(Equipo equipo) {
        validarInscripcionesAbiertas();
        if (modalidad != ModalidadTorneo.CONJUNTO) throw new IllegalStateException("Este torneo no es de deporte de conjunto.");
        if (equipo == null || !equipo.isActivo()) throw new IllegalArgumentException("El equipo debe estar activo.");
        if (!aceptaEquipo(equipo))
            throw new IllegalArgumentException("El equipo no corresponde al deporte y la categoría del torneo.");
        List<Socio> jugadores = new ArrayList<>();
        for (InscripcionEquipo i : equipo.getInscripcionesActivas()) if (!i.getSocio().tieneSancionVigente()) jugadores.add(i.getSocio());
        if (jugadores.size() < deporte.getMinJugadores()) throw new IllegalArgumentException("El equipo no tiene una nómina completa de jugadores habilitados.");
        List<Usuario> integrantes = new ArrayList<>(jugadores);
        validarPersonasNoInscritas(integrantes);
        int[] r = equipo.resumenResultados();
        int puntaje = 3 * r[1] + r[2];
        return agregarInscripcion(equipo.getNombre(), "Club Deportivo Séneca", equipo, integrantes, null, puntaje, false);
    }

    public boolean aceptaEquipo(Equipo equipo) {
        if (equipo == null || equipo.getDeporte() == null || equipo.getCategoria() == null
                || modalidad != ModalidadTorneo.CONJUNTO || deporte == null || categoria == null) return false;
        return equipo.getDeporte().getNombre().equalsIgnoreCase(deporte.getNombre())
                && equipo.getCategoria().getNombre().equalsIgnoreCase(categoria.getNombre())
                && equipo.getCategoria().getEdadMinima() == categoria.getEdadMinima()
                && equipo.getCategoria().getEdadMaxima() == categoria.getEdadMaxima();
    }

    private InscripcionTorneo agregarInscripcion(String nombre, String afiliacion, Equipo equipo,
            List<Usuario> usuarios, List<String> externos, int puntaje, boolean empleadoExento) {
        InscripcionTorneo inscripcion = new InscripcionTorneo(this, nombre, afiliacion, equipo, usuarios, externos,
                puntaje, Reloj.ahora(), empleadoExento ? 0 : valorInscripcion);
        inscripciones.add(inscripcion);
        recalcularCupos(false);
        return inscripcion;
    }

    private void validarModalidadIndividual() {
        if (modalidad == ModalidadTorneo.CONJUNTO) throw new IllegalStateException("Este torneo recibe equipos completos, no inscripciones individuales.");
    }

    private void validarPersonasNoInscritas(List<Usuario> usuarios) {
        if (usuarios == null || usuarios.isEmpty()) throw new IllegalArgumentException("Debe haber al menos un integrante.");
        for (int i = 0; i < usuarios.size(); i++) {
            Usuario usuario = usuarios.get(i);
            if (usuario == null) throw new IllegalArgumentException("El integrante es obligatorio.");
            for (int j = 0; j < i; j++) if (usuarios.get(j) == usuario) throw new IllegalArgumentException("No se puede repetir un integrante.");
            for (InscripcionTorneo existente : inscripciones)
                if (existente.getEstado() != EstadoInscripcionTorneo.RETIRADA && existente.incluye(usuario))
                    throw new IllegalArgumentException(usuario.getNombre() + " ya tiene una inscripción en este torneo.");
        }
    }

    private void validarAfiliadosNoDuplicados(List<String> nombres) {
        for (int i = 0; i < nombres.size(); i++) {
            String nombre = nombres.get(i);
            for (int j = 0; j < i; j++)
                if (nombres.get(j).equalsIgnoreCase(nombre)) throw new IllegalArgumentException("Un integrante no se puede repetir en la misma inscripción.");
            for (InscripcionTorneo existente : inscripciones)
                if (existente.getEstado() != EstadoInscripcionTorneo.RETIRADA)
                    for (String previo : existente.getIntegrantesExternos())
                        if (previo.equalsIgnoreCase(nombre)) throw new IllegalArgumentException(nombre + " ya tiene una inscripción en este torneo.");
        }
    }

    public void retirar(InscripcionTorneo inscripcion) {
        validarInscripcionesAbiertas();
        if (inscripcion == null || inscripcion.getTorneo() != this || !inscripciones.contains(inscripcion))
            throw new IllegalArgumentException("La inscripción no pertenece a este torneo.");
        if (inscripcion.getEstado() == EstadoInscripcionTorneo.RETIRADA) throw new IllegalStateException("La inscripción ya fue retirada.");
        inscripcion.cambiarEstado(EstadoInscripcionTorneo.RETIRADA, false);
        recalcularCupos(false);
    }

    private void recalcularCupos(boolean liberarPreferenciales) {
        List<InscripcionTorneo> candidatas = new ArrayList<>();
        for (InscripcionTorneo i : inscripciones)
            if (i.getEstado() != EstadoInscripcionTorneo.RETIRADA) {
                candidatas.add(i);
                i.cambiarEstado(EstadoInscripcionTorneo.LISTA_ESPERA, false);
            }
        Comparator<InscripcionTorneo> porPuntaje = Comparator.comparingInt(InscripcionTorneo::getPuntajeDesempeno).reversed()
                .thenComparing(InscripcionTorneo::getFechaInscripcion);
        List<InscripcionTorneo> prioridad = new ArrayList<>(candidatas);
        prioridad.sort(porPuntaje);
        int reservados = liberarPreferenciales ? 0 : Math.min(getCuposPreferenciales(), cupoMaximo);
        List<InscripcionTorneo> seleccionadas = new ArrayList<>();
        for (int i = 0; i < prioridad.size() && i < reservados; i++) {
            prioridad.get(i).cambiarEstado(EstadoInscripcionTorneo.INSCRITA, true);
            seleccionadas.add(prioridad.get(i));
        }
        int cuposRegulares = cupoMaximo - reservados;
        List<InscripcionTorneo> porLlegada = new ArrayList<>(candidatas);
        porLlegada.sort(Comparator.comparing(InscripcionTorneo::getFechaInscripcion));
        int ocupadosRegulares = 0;
        for (InscripcionTorneo i : porLlegada) {
            if (seleccionadas.contains(i)) continue;
            if (ocupadosRegulares < cuposRegulares) {
                i.cambiarEstado(EstadoInscripcionTorneo.INSCRITA, false);
                seleccionadas.add(i);
                ocupadosRegulares++;
            } else i.cambiarEstado(EstadoInscripcionTorneo.LISTA_ESPERA, false);
        }
    }

    public void iniciar() {
        if (estado != EstadoTorneo.INSCRIPCIONES_ABIERTAS) throw new IllegalStateException("El torneo no está esperando inicio.");
        if (Reloj.ahora().toLocalDate().isBefore(fechaEvento)) throw new IllegalStateException("El torneo no puede iniciar antes de la fecha programada.");
        if (getInscripcionesActivas().size() < 2) throw new IllegalStateException("Se requieren al menos dos participantes inscritos para iniciar.");
        // Los cupos preferenciales ocupados se conservan; los que quedaron vacíos pasan a ser regulares
        // (nadie en espera los necesita: el cupo preferencial siempre lo toma primero el mejor puntaje).
        recalcularCupos(false);
        estado = EstadoTorneo.EN_CURSO;
    }

    public EncuentroTorneo programarEncuentro(InscripcionTorneo a, InscripcionTorneo b, LocalDateTime fechaHora, String escenario) {
        if (estado != EstadoTorneo.EN_CURSO) throw new IllegalStateException("El torneo debe estar en curso para programar encuentros.");
        validarParticipantesActivos(a, b);
        if (fechaHora == null || escenario == null || escenario.trim().isEmpty())
            throw new IllegalArgumentException("La fecha y el escenario son obligatorios.");
        if (fechaHora.toLocalDate().isBefore(fechaEvento)) throw new IllegalArgumentException("El encuentro no puede preceder a la fecha del torneo.");
        for (EncuentroTorneo e : encuentros)
            if (!e.isFinalizado() && e.getFechaHora().equals(fechaHora)
                    && (e.getParticipanteA() == a || e.getParticipanteB() == a || e.getParticipanteA() == b || e.getParticipanteB() == b))
                throw new IllegalStateException("Un participante ya tiene un encuentro a esa hora.");
        EncuentroTorneo encuentro = new EncuentroTorneo(this, a, b, fechaHora, escenario);
        encuentros.add(encuentro);
        return encuentro;
    }

    private void validarParticipantesActivos(InscripcionTorneo a, InscripcionTorneo b) {
        if (a == null || b == null || a == b || a.getTorneo() != this || b.getTorneo() != this
                || !a.isActiva() || !b.isActiva())
            throw new IllegalArgumentException("El encuentro requiere dos participantes activos y distintos de este torneo.");
    }

    public void registrarResultado(EncuentroTorneo encuentro, int marcadorA, int marcadorB) {
        if (estado != EstadoTorneo.EN_CURSO) throw new IllegalStateException("El torneo no está en curso.");
        if (encuentro == null || encuentro.getTorneo() != this || !encuentros.contains(encuentro))
            throw new IllegalArgumentException("El encuentro no pertenece a este torneo.");
        encuentro.registrarResultado(marcadorA, marcadorB);
    }

    /** Registra el orden final. El primer participante recreativo obtiene el bono; el premio competitivo pasa al primero elegible. */
    public void finalizar(List<InscripcionTorneo> ordenFinal) {
        if (estado != EstadoTorneo.EN_CURSO) throw new IllegalStateException("Solo se puede finalizar un torneo en curso.");
        for (EncuentroTorneo encuentro : encuentros)
            if (!encuentro.isFinalizado()) throw new IllegalStateException("Hay encuentros pendientes de resultado.");
        List<InscripcionTorneo> activas = getInscripcionesActivas();
        if (ordenFinal == null || ordenFinal.size() != activas.size() || !ordenFinal.containsAll(activas))
            throw new IllegalArgumentException("El orden final debe incluir exactamente a todas las inscripciones activas.");
        for (int i = 0; i < ordenFinal.size(); i++) {
            InscripcionTorneo actual = ordenFinal.get(i);
            if (actual == null || actual.getTorneo() != this || !activas.contains(actual))
                throw new IllegalArgumentException("El orden final contiene una inscripción ajena o inactiva.");
            for (int j = 0; j < i; j++) if (ordenFinal.get(j) == actual) throw new IllegalArgumentException("El orden final repite un participante.");
            actual.asignarPosicion(i + 1);
            actual.asignarBono(0);
            actual.asignarPremioEfectivo(0);
        }
        if (tipo == TipoTorneo.RECREATIVO) entregarBono(ordenFinal.get(0));
        else entregarPremio(ordenFinal);
        estado = EstadoTorneo.FINALIZADO;
    }

    private void entregarBono(InscripcionTorneo ganador) {
        ganador.asignarBono(valorBono);
        for (Usuario usuario : ganador.getIntegrantes())
            if (usuario instanceof Socio) ((Socio) usuario).acumularBonoTorneo(valorBono);
    }

    private void entregarPremio(List<InscripcionTorneo> ordenFinal) {
        double premio = getTotalRecaudado();
        if (premio <= 0) return;
        for (InscripcionTorneo participante : ordenFinal) {
            if (participante.puedeRecibirPremioEfectivo()) {
                participante.asignarPremioEfectivo(premio);
                return;
            }
        }
    }

    public double getTotalRecaudado() {
        double total = 0;
        for (InscripcionTorneo i : getInscripcionesActivas()) total += i.getValorInscripcion();
        return total;
    }

    public int getCuposPreferenciales() { return (int) Math.ceil(cupoMaximo * 0.20); }
    public int getCuposOcupados() { return getInscripcionesActivas().size(); }
    public int getCuposDisponibles() { return Math.max(0, cupoMaximo - getCuposOcupados()); }
    public List<InscripcionTorneo> getInscripcionesActivas() {
        List<InscripcionTorneo> activas = new ArrayList<>();
        for (InscripcionTorneo i : inscripciones) if (i.isActiva()) activas.add(i);
        return activas;
    }
    public List<InscripcionTorneo> getListaEspera() {
        List<InscripcionTorneo> espera = new ArrayList<>();
        for (InscripcionTorneo i : inscripciones) if (i.estaEnEspera()) espera.add(i);
        return espera;
    }
    public List<InscripcionTorneo> getInscripciones() { return Collections.unmodifiableList(inscripciones); }
    public List<EncuentroTorneo> getEncuentros() { return Collections.unmodifiableList(encuentros); }
    public List<EncuentroTorneo> getEncuentrosPendientes() {
        List<EncuentroTorneo> pendientes = new ArrayList<>();
        for (EncuentroTorneo e : encuentros) if (!e.isFinalizado()) pendientes.add(e);
        return pendientes;
    }

    public String historialDetallado() {
        StringBuilder sb = new StringBuilder();
        sb.append(nombre).append(" | ").append(tipo).append(" | ").append(modalidad)
          .append(" | estado: ").append(estado).append(" | fecha: ").append(fechaEvento).append('\n');
        sb.append("Cupos: ").append(getCuposOcupados()).append('/').append(cupoMaximo)
          .append(" | preferenciales: ").append(getCuposPreferenciales())
          .append(" | recaudo: $").append(String.format(java.util.Locale.ROOT, "%.0f", getTotalRecaudado())).append('\n');
        sb.append("--- Participantes e historial de posiciones ---\n");
        for (InscripcionTorneo i : inscripciones) {
            sb.append(i.getNombre()).append(" | integrantes: ").append(i.resumenIntegrantes())
              .append(" | ").append(i.getEstado())
              .append(i.isPrioritaria() ? " | cupo preferencial" : "")
              .append(i.getPosicionFinal() > 0 ? " | posición: " + i.getPosicionFinal() : "")
              .append(i.getPremioEfectivo() > 0 ? " | premio efectivo: $" + String.format(java.util.Locale.ROOT, "%.0f", i.getPremioEfectivo())
                      + " para " + i.resumenBeneficiariosPremio() : "")
              .append(i.getBonoOtorgado() > 0 ? " | bono: $" + String.format(java.util.Locale.ROOT, "%.0f", i.getBonoOtorgado()) : "")
              .append('\n');
        }
        sb.append("--- Encuentros ---\n");
        if (encuentros.isEmpty()) sb.append("Sin encuentros registrados.\n");
        for (EncuentroTorneo e : encuentros)
            sb.append(e.getFechaHora()).append(" | ").append(e.getParticipanteA().getNombre()).append(" vs ")
              .append(e.getParticipanteB().getNombre()).append(" | ").append(e.getMarcador())
              .append(" | escenario: ").append(e.getEscenario()).append('\n');
        return sb.toString();
    }

    public String getNombre() { return nombre; }
    public TipoTorneo getTipo() { return tipo; }
    public ModalidadTorneo getModalidad() { return modalidad; }
    public DeporteConjunto getDeporte() { return deporte; }
    public Categoria getCategoria() { return categoria; }
    public DisciplinaIndividual getDisciplina() { return disciplina; }
    public String getNivel() { return nivel; }
    public int getCupoMaximo() { return cupoMaximo; }
    public LocalDate getFechaEvento() { return fechaEvento; }
    public double getValorInscripcion() { return valorInscripcion; }
    public double getValorBono() { return valorBono; }
    public EstadoTorneo getEstado() { return estado; }

    @Override public String toString() {
        String categoriaNivel = modalidad == ModalidadTorneo.CONJUNTO
                ? deporte.getNombre() + " / " + categoria.getNombre()
                : disciplina.getClass().getSimpleName() + " / " + nivel;
        return nombre + " | " + tipo + " | " + categoriaNivel + " | " + fechaEvento + " | " + estado
                + " | cupos " + getCuposOcupados() + "/" + cupoMaximo;
    }
}
