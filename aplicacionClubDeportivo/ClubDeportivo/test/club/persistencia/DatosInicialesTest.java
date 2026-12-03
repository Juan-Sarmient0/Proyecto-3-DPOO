package club.persistencia;

import club.modelo.SistemaClub;
import club.modelo.administracion.ProgramacionSemanal;
import club.modelo.administracion.SolicitudCambioTurno;
import club.modelo.administracion.Turno;
import club.modelo.competencias.Competencia;
import club.modelo.competencias.PartidoCompetencia;
import club.modelo.deportesconjunto.Equipo;
import club.modelo.deportesindividuales.DisciplinaIndividual;
import club.modelo.deportesindividuales.Tenis;
import club.modelo.usuarios.Administrador;
import club.modelo.usuarios.Entrenador;
import club.modelo.usuarios.Socio;
import static org.junit.Assert.*;

import java.time.DayOfWeek;
import java.time.LocalTime;

import org.junit.Before;
import org.junit.Test;

/** Los datos de demostración deben respetar las mismas reglas que el resto del sistema. */
public class DatosInicialesTest {
    private SistemaClub sistema;

    @Before
    public void preparar() {
        sistema = new SistemaClub();
        DatosIniciales.completar(sistema);
    }

    @Test
    public void lasCredencialesDeDemostracionFuncionanConSuRol() {
        assertTrue(sistema.autenticar("admin", "admin123") instanceof Administrador);
        assertTrue(sistema.autenticar("entrenador.demo", "entre123") instanceof Entrenador);
        assertNotNull(sistema.autenticar("fisio.demo", "fisio123"));
        assertTrue(sistema.autenticar("socio.demo", "demo123") instanceof Socio);
        assertTrue(sistema.autenticar("jugador14", "demo123") instanceof Socio);
    }

    @Test
    public void laProgramacionDeTurnosCumpleLaCoberturaMinima() {
        assertEquals(7, sistema.getEmpleados().size());
        assertTrue(new ProgramacionSemanal(sistema.getEmpleados()).bloquesSinCobertura().isEmpty());
    }

    @Test
    public void unCambioDeTurnoDelLunesEnLaMananaSePuedeAprobar() {
        Entrenador carlos = (Entrenador) sistema.buscarUsuario("entrenador.demo");
        Turno lunes = null;
        for (Turno t : carlos.getTurnos()) if (t.getDia() == DayOfWeek.MONDAY) lunes = t;
        SolicitudCambioTurno s = carlos.solicitarCambioTurno(lunes, new Turno(DayOfWeek.MONDAY, LocalTime.of(14, 0), LocalTime.of(23, 0)));
        ((Administrador) sistema.buscarUsuario("admin")).resolverCambioTurno(s, sistema.getEmpleados(), true, null);
        assertEquals("Aprobada", s.getEstado());
    }

    @Test
    public void losEquiposPuedenJugarYLaCompetenciaTienePartidosPropuestosYProgramados() {
        assertEquals(2, sistema.getEquiposActivos().size());
        for (Equipo e : sistema.getEquiposActivos())
            assertTrue(e.getInscripcionesActivas().size() >= e.getDeporte().getMinJugadores());

        Competencia liga = sistema.getCompetencias().get(0);
        assertEquals(3, liga.getPartidos().size());
        int programados = 0;
        for (PartidoCompetencia p : liga.getPartidos()) if (p.isProgramado()) programados++;
        assertEquals(1, programados);
        PartidoCompetencia programado = liga.getPartidos().get(0);
        assertSame(sistema.buscarUsuario("entrenador.demo"), programado.getEntrenadorResponsable());
        ((Entrenador) sistema.buscarUsuario("entrenador.demo")).registrarResultadoOficial(programado, 2, 0);
        assertTrue(programado.isFinalizado());
    }

    @Test
    public void losSociosDeDemostracionEstanEnTenisConNivelesCompatibles() {
        Tenis tenis = null;
        for (DisciplinaIndividual d : sistema.getDisciplinas()) if (d instanceof Tenis) tenis = (Tenis) d;
        Socio ana = (Socio) sistema.buscarUsuario("socio.demo");
        Socio juan = (Socio) sistema.buscarUsuario("socio.demo2");
        assertTrue(tenis.tieneInscripcionActiva(ana));
        assertTrue(tenis.tieneInscripcionActiva(juan));
        club.modelo.Reloj.fijar(java.time.LocalDateTime.of(2030, 1, 1, 8, 0));
        try {
            club.modelo.instalaciones.Reserva r = ana.reservarInstalacion(tenis.getInstalaciones().get(0),
                    java.time.LocalDateTime.of(2030, 1, 2, 9, 0), java.time.LocalDateTime.of(2030, 1, 2, 10, 0), 2, "sencillos");
            assertNotNull(ana.programarPartidoPractica(r, java.util.Arrays.asList(juan), null));
        } finally {
            club.modelo.Reloj.usarRelojDelSistema();
        }
    }

    private club.modelo.torneos.TorneoInterno torneo(String nombre) {
        for (club.modelo.torneos.TorneoInterno t : sistema.getTorneosInternos()) if (t.getNombre().equals(nombre)) return t;
        throw new AssertionError("No existe el torneo " + nombre);
    }

    @Test
    public void losDatosIncluyenTorneosRecreativosCompetitivosYUnoFinalizado() {
        assertEquals(4, sistema.getTorneosInternos().size());
        assertEquals(club.modelo.torneos.TipoTorneo.RECREATIVO, torneo("Copa Séneca de Tenis").getTipo());
        assertEquals(club.modelo.torneos.ModalidadTorneo.DOBLES, torneo("Dobles de Pádel").getModalidad());
        assertEquals(club.modelo.torneos.ModalidadTorneo.CONJUNTO, torneo("Mini Campeonato de Fútbol").getModalidad());
        assertEquals(club.modelo.torneos.EstadoTorneo.FINALIZADO, torneo("Relámpago de Pádel").getEstado());
    }

    @Test
    public void losTorneosAbiertosTienenParticipantesDeTodosLosTipos() {
        club.modelo.torneos.TorneoInterno copa = torneo("Copa Séneca de Tenis");
        assertEquals(3, copa.getCuposOcupados());
        boolean empleado = false, externo = false;
        for (club.modelo.torneos.InscripcionTorneo i : copa.getInscripciones()) {
            if (i.incluyeEmpleado()) empleado = true;
            if (!i.getIntegrantesExternos().isEmpty()) externo = true;
        }
        assertTrue(empleado);
        assertTrue(externo);
        assertEquals(1, torneo("Dobles de Pádel").getCuposOcupados());
        assertEquals(2, torneo("Mini Campeonato de Fútbol").getCuposOcupados());
        assertEquals(100000, torneo("Mini Campeonato de Fútbol").getTotalRecaudado(), 0.0);
    }

    @Test
    public void elTorneoFinalizadoTieneEncuentrosPosicionesYPremio() {
        club.modelo.torneos.TorneoInterno t = torneo("Relámpago de Pádel");
        assertEquals(3, t.getEncuentros().size());
        assertEquals(80000, t.getTotalRecaudado(), 0.0);
        club.modelo.torneos.InscripcionTorneo campeon = null;
        for (club.modelo.torneos.InscripcionTorneo i : t.getInscripciones()) if (i.getPosicionFinal() == 1) campeon = i;
        assertNotNull(campeon);
        assertEquals(80000, campeon.getPremioEfectivo(), 0.0);
        assertTrue(t.historialDetallado().contains("posición: 1"));
    }

    @Test
    public void crearLosDatosNoCambiaElRelojQueEstuvieraFijado() {
        club.modelo.Reloj.fijar(java.time.LocalDateTime.of(2030, 1, 1, 8, 0));
        try {
            SistemaClub otro = new SistemaClub();
            DatosIniciales.completar(otro);
            assertEquals(java.time.LocalDateTime.of(2030, 1, 1, 8, 0), club.modelo.Reloj.ahora());
        } finally {
            club.modelo.Reloj.usarRelojDelSistema();
        }
        SistemaClub conRelojReal = new SistemaClub();
        DatosIniciales.completar(conRelojReal);
        assertNull(club.modelo.Reloj.fijado());
    }
}
