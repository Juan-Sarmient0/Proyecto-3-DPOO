package club.modelo.torneos;


import club.modelo.deportesconjunto.Equipo;
import club.modelo.usuarios.Empleado;
import club.modelo.usuarios.Usuario;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Un cupo del torneo: un equipo, un jugador o una pareja. */
public class InscripcionTorneo implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    private TorneoInterno torneo;
    private String nombre;
    private String afiliacion;
    private Equipo equipo;
    private List<Usuario> integrantes = new ArrayList<>();
    private List<String> integrantesExternos = new ArrayList<>();
    private int puntajeDesempeno;
    private LocalDateTime fechaInscripcion;
    private EstadoInscripcionTorneo estado = EstadoInscripcionTorneo.LISTA_ESPERA;
    private boolean prioritaria;
    private double valorInscripcion;
    private int posicionFinal;
    private double premioEfectivo;
    private List<Usuario> beneficiariosPremio = new ArrayList<>();
    private List<String> beneficiariosExternosPremio = new ArrayList<>();
    private double bonoOtorgado;

    InscripcionTorneo(TorneoInterno torneo, String nombre, String afiliacion, Equipo equipo,
            List<Usuario> integrantes, List<String> integrantesExternos, int puntajeDesempeno,
            LocalDateTime fechaInscripcion, double valorInscripcion) {
        if (torneo == null || nombre == null || nombre.trim().isEmpty() || fechaInscripcion == null)
            throw new IllegalArgumentException("El torneo, el nombre y la fecha de inscripción son obligatorios.");
        if (puntajeDesempeno < 0 || valorInscripcion < 0)
            throw new IllegalArgumentException("El puntaje y el valor de inscripción no pueden ser negativos.");
        this.torneo = torneo;
        this.nombre = nombre.trim();
        this.afiliacion = afiliacion == null ? "" : afiliacion.trim();
        this.equipo = equipo;
        if (integrantes != null) this.integrantes.addAll(integrantes);
        if (integrantesExternos != null) this.integrantesExternos.addAll(integrantesExternos);
        this.puntajeDesempeno = puntajeDesempeno;
        this.fechaInscripcion = fechaInscripcion;
        this.valorInscripcion = valorInscripcion;
    }

    public TorneoInterno getTorneo() { return torneo; }
    public String getNombre() { return nombre; }
    public String getAfiliacion() { return afiliacion; }
    public Equipo getEquipo() { return equipo; }
    public List<Usuario> getIntegrantes() { return Collections.unmodifiableList(integrantes); }
    public List<String> getIntegrantesExternos() { return Collections.unmodifiableList(integrantesExternos); }
    public int getPuntajeDesempeno() { return puntajeDesempeno; }
    public LocalDateTime getFechaInscripcion() { return fechaInscripcion; }
    public EstadoInscripcionTorneo getEstado() { return estado; }
    public boolean isPrioritaria() { return prioritaria; }
    public double getValorInscripcion() { return valorInscripcion; }
    public int getPosicionFinal() { return posicionFinal; }
    public double getPremioEfectivo() { return premioEfectivo; }
    public List<Usuario> getBeneficiariosPremio() { return Collections.unmodifiableList(beneficiariosPremio); }
    public List<String> getBeneficiariosExternosPremio() { return Collections.unmodifiableList(beneficiariosExternosPremio); }
    public double getBonoOtorgado() { return bonoOtorgado; }
    public boolean isActiva() { return estado == EstadoInscripcionTorneo.INSCRITA; }
    public boolean estaEnEspera() { return estado == EstadoInscripcionTorneo.LISTA_ESPERA; }

    public boolean incluye(Usuario usuario) {
        if (usuario == null) return false;
        if (integrantes.contains(usuario)) return true;
        if (equipo != null)
            for (club.modelo.deportesconjunto.InscripcionEquipo i : equipo.getInscripcionesActivas())
                if (i.getSocio() == usuario) return true;
        return false;
    }

    public boolean incluyeEmpleado() {
        for (Usuario usuario : integrantes) if (usuario instanceof Empleado) return true;
        return false;
    }

    public String resumenIntegrantes() {
        List<String> nombres = new ArrayList<>();
        for (Usuario usuario : integrantes) nombres.add(usuario.getNombre());
        nombres.addAll(integrantesExternos);
        if (nombres.isEmpty() && equipo != null)
            for (club.modelo.deportesconjunto.InscripcionEquipo i : equipo.getInscripcionesActivas()) nombres.add(i.getSocio().getNombre());
        return nombres.isEmpty() ? "sin detalle de integrantes" : String.join(", ", nombres);
    }

    void cambiarEstado(EstadoInscripcionTorneo nuevo, boolean esPrioritaria) {
        estado = nuevo;
        prioritaria = nuevo == EstadoInscripcionTorneo.INSCRITA && esPrioritaria;
    }

    void asignarPosicion(int posicion) { posicionFinal = posicion; }
    void asignarPremioEfectivo(double valor) {
        premioEfectivo = valor;
        beneficiariosPremio.clear();
        beneficiariosExternosPremio.clear();
        if (valor <= 0) return;
        for (Usuario usuario : integrantes) if (!(usuario instanceof Empleado)) beneficiariosPremio.add(usuario);
        if (integrantes.isEmpty()) beneficiariosExternosPremio.addAll(integrantesExternos);
    }
    boolean puedeRecibirPremioEfectivo() {
        if (integrantes.isEmpty()) return !integrantesExternos.isEmpty();
        for (Usuario usuario : integrantes) if (!(usuario instanceof Empleado)) return true;
        return false;
    }
    public String resumenBeneficiariosPremio() {
        List<String> nombres = new ArrayList<>();
        for (Usuario usuario : beneficiariosPremio) nombres.add(usuario.getNombre());
        nombres.addAll(beneficiariosExternosPremio);
        return String.join(", ", nombres);
    }
    void asignarBono(double valor) { bonoOtorgado = valor; }

    @Override public String toString() { return nombre; }
}
