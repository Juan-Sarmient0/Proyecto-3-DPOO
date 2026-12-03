package club.modelo.torneos;

import java.time.LocalDateTime;

/** Partido o encuentro programado entre dos inscripciones del mismo torneo. */
public class EncuentroTorneo implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    private TorneoInterno torneo;
    private InscripcionTorneo participanteA;
    private InscripcionTorneo participanteB;
    private LocalDateTime fechaHora;
    private String escenario;
    private int marcadorA;
    private int marcadorB;
    private boolean finalizado;

    EncuentroTorneo(TorneoInterno torneo, InscripcionTorneo participanteA, InscripcionTorneo participanteB,
            LocalDateTime fechaHora, String escenario) {
        this.torneo = torneo;
        this.participanteA = participanteA;
        this.participanteB = participanteB;
        this.fechaHora = fechaHora;
        this.escenario = escenario.trim();
    }

    void registrarResultado(int a, int b) {
        if (finalizado) throw new IllegalStateException("El encuentro ya tiene resultado.");
        if (a < 0 || b < 0) throw new IllegalArgumentException("Los marcadores no pueden ser negativos.");
        if (torneo.getModalidad() != ModalidadTorneo.CONJUNTO && a == b)
            throw new IllegalArgumentException("Un encuentro individual no puede terminar empatado.");
        marcadorA = a;
        marcadorB = b;
        finalizado = true;
    }

    public TorneoInterno getTorneo() { return torneo; }
    public InscripcionTorneo getParticipanteA() { return participanteA; }
    public InscripcionTorneo getParticipanteB() { return participanteB; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public String getEscenario() { return escenario; }
    public int getMarcadorA() { return marcadorA; }
    public int getMarcadorB() { return marcadorB; }
    public boolean isFinalizado() { return finalizado; }
    public String getMarcador() { return finalizado ? marcadorA + " - " + marcadorB : "Pendiente"; }
    public InscripcionTorneo getGanador() {
        if (!finalizado || marcadorA == marcadorB) return null;
        return marcadorA > marcadorB ? participanteA : participanteB;
    }
}
