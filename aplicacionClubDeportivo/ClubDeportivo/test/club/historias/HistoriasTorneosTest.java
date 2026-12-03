package club.historias;

import club.apoyo.Fabrica;import club.modelo.Reloj;
import club.modelo.SistemaClub;
import club.modelo.administracion.Turno;
import club.modelo.deportesconjunto.Categoria;
import club.modelo.deportesconjunto.DeporteConjunto;
import club.modelo.deportesconjunto.Equipo;
import club.modelo.deportesconjunto.Futbol;
import club.modelo.deportesindividuales.Padel;
import club.modelo.deportesindividuales.Tenis;
import club.modelo.tienda.Existencia;
import club.modelo.tienda.Producto;
import club.modelo.tienda.ProductoTienda;
import club.modelo.tienda.TipoPromocion;
import club.modelo.tienda.Transaccion;
import club.modelo.torneos.EncuentroTorneo;
import club.modelo.torneos.EstadoInscripcionTorneo;
import club.modelo.torneos.EstadoTorneo;
import club.modelo.torneos.InscripcionTorneo;
import club.modelo.torneos.ModalidadTorneo;
import club.modelo.torneos.TipoTorneo;
import club.modelo.torneos.TorneoInterno;
import club.modelo.usuarios.Entrenador;
import club.modelo.usuarios.Fisioterapeuta;
import club.modelo.usuarios.Socio;
import static org.junit.Assert.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Torneos internos (enunciado de la entrega única): creación, inscripción y retiro, cupos preferenciales,
 * empleados, externos, desarrollo del torneo, premio o bono, historial y uso del bono en una compra.
 * El reloj se fija en una fecha anterior al torneo; el día del torneo es un domingo (sin turnos de empleados).
 */
public class HistoriasTorneosTest {
    private static final LocalDate DOMINGO = LocalDate.of(2030, 5, 12);
    private static final LocalDate LUNES = LocalDate.of(2030, 5, 13);

    private SistemaClub sistema;
    private Tenis tenis;
    private Padel padel;
    private int consecutivo;

    @Before
    public void preparar() {
        Reloj.fijar(LocalDateTime.of(2030, 5, 1, 8, 0));
        sistema = new SistemaClub();
        tenis = Fabrica.tenis(2);
        padel = Fabrica.padel();
        sistema.registrarDisciplina(tenis);
        sistema.registrarDisciplina(padel);
        consecutivo = 0;
    }

    @After
    public void restaurar() {
        Reloj.usarRelojDelSistema();
    }

    // ------------------------------------------------------------------ ayudas
    private Socio jugador(Tenis disciplina, String nivel) {
        Socio s = Fabrica.registrar(sistema, Fabrica.socio("tenista" + (++consecutivo)));
        s.inscribirseEnDisciplina(disciplina, nivel);
        return s;
    }

    private Socio jugadorPadel(String nivel) {
        Socio s = Fabrica.registrar(sistema, Fabrica.socio("padelista" + (++consecutivo)));
        s.inscribirseEnDisciplina(padel, nivel);
        return s;
    }

    private TorneoInterno tenisRecreativo(int cupos) {
        TorneoInterno t = new TorneoInterno("Copa de tenis", TipoTorneo.RECREATIVO, tenis, "Intermedio", false, cupos, DOMINGO, 0, 20000);
        sistema.registrarTorneoInterno(t);
        return t;
    }

    private TorneoInterno tenisCompetitivo(int cupos, double tarifa) {
        TorneoInterno t = new TorneoInterno("Abierto de tenis", TipoTorneo.COMPETITIVO, tenis, "Intermedio", false, cupos, DOMINGO, tarifa, 0);
        sistema.registrarTorneoInterno(t);
        return t;
    }

    private TorneoInterno padelDobles(int cupos) {
        TorneoInterno t = new TorneoInterno("Dobles de pádel", TipoTorneo.RECREATIVO, padel, "Principiante", true, cupos, DOMINGO, 0, 15000);
        sistema.registrarTorneoInterno(t);
        return t;
    }

    private static final DeporteConjunto FUTBOL = new Futbol("Fútbol", 7);
    private static final Categoria ABIERTA = Fabrica.abierta();

    private TorneoInterno futbol(TipoTorneo tipo, int cupos) {
        TorneoInterno t = new TorneoInterno("Mini campeonato", tipo, FUTBOL, ABIERTA, cupos, DOMINGO,
                tipo == TipoTorneo.COMPETITIVO ? 50000 : 0, tipo == TipoTorneo.RECREATIVO ? 10000 : 0);
        sistema.registrarTorneoInterno(t);
        return t;
    }

    private Equipo equipo(String nombre, int jugadores) {
        Equipo e = Fabrica.equipoConJugadores(nombre, jugadores, FUTBOL, ABIERTA);
        sistema.registrarEquipo(e);
        return e;
    }

    private Entrenador entrenador(String login) {
        Entrenador e = new Entrenador(login, "clave123", "Entrenador " + login, "COD-" + login);
        sistema.registrarUsuario(e);
        return e;
    }

    /** Inscribe a los jugadores indicados, juega el torneo en una sola ronda de dos y lo finaliza. */
    private void llegarAlDiaDelTorneo() {
        Reloj.fijar(DOMINGO.atTime(9, 0));
    }

    private static List<InscripcionTorneo> inscritas(TorneoInterno t) {
        return t.getInscripcionesActivas();
    }

    // ------------------------------------------------------------------ creación y administración
    @Test
    public void elAdministradorCreaTorneosRecreativosYCompetitivosDeConjuntoEIndividual() {
        TorneoInterno a = futbol(TipoTorneo.RECREATIVO, 4);
        TorneoInterno b = tenisCompetitivo(8, 30000);
        assertEquals(ModalidadTorneo.CONJUNTO, a.getModalidad());
        assertEquals(ModalidadTorneo.INDIVIDUAL, b.getModalidad());
        assertEquals(EstadoTorneo.INSCRIPCIONES_ABIERTAS, a.getEstado());
        assertEquals(2, sistema.getTorneosInternos().size());
    }

    @Test
    public void puedeHaberVariosTorneosSimultaneos() {
        tenisRecreativo(8);
        padelDobles(4);
        futbol(TipoTorneo.COMPETITIVO, 4);
        assertEquals(3, sistema.getTorneosInternos().size());
    }

    @Test
    public void unTorneoRecreativoNoCobraInscripcionYEntregaBono() {
        TorneoInterno t = tenisRecreativo(8);
        assertEquals(0, t.getValorInscripcion(), 0.0);
        assertEquals(20000, t.getValorBono(), 0.0);
        assertEquals(0, t.inscribirSocio(jugador(tenis, "Intermedio"), null).getValorInscripcion(), 0.0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void unTorneoRecreativoExigeUnBonoPositivo() {
        new TorneoInterno("Sin bono", TipoTorneo.RECREATIVO, tenis, "Intermedio", false, 8, DOMINGO, 0, 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void unTorneoCompetitivoExigeTarifaPositiva() {
        new TorneoInterno("Sin tarifa", TipoTorneo.COMPETITIVO, tenis, "Intermedio", false, 8, DOMINGO, 0, 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void unTorneoNecesitaAlMenosDosCupos() {
        new TorneoInterno("Un cupo", TipoTorneo.RECREATIVO, tenis, "Intermedio", false, 1, DOMINGO, 0, 1000);
    }

    @Test(expected = IllegalArgumentException.class)
    public void elNivelDeUnTorneoIndividualDebeSerValido() {
        new TorneoInterno("Nivel raro", TipoTorneo.RECREATIVO, tenis, "Experto", false, 8, DOMINGO, 0, 1000);
    }

    @Test(expected = IllegalArgumentException.class)
    public void noSeRegistranDosTorneosConElMismoNombreYFecha() {
        tenisRecreativo(8);
        tenisRecreativo(4);
    }

    // ------------------------------------------------------------------ inscripción
    @Test
    public void unEquipoCompletoSeInscribeEnUnTorneoDeConjunto() {
        TorneoInterno t = futbol(TipoTorneo.RECREATIVO, 4);
        InscripcionTorneo i = t.inscribirEquipo(equipo("Equipo A", 8));
        assertTrue(i.isActiva());
        assertEquals(1, t.getCuposOcupados());
        assertEquals(3, t.getCuposDisponibles());
    }

    @Test(expected = IllegalArgumentException.class)
    public void unEquipoDeOtroDeporteOCategoriaNoPuedeInscribirse() {
        TorneoInterno t = futbol(TipoTorneo.RECREATIVO, 4);
        Equipo otro = Fabrica.equipoConJugadores("Equipo voleibol", 8, new club.modelo.deportesconjunto.Voleibol("Voleibol", 6), ABIERTA);
        t.inscribirEquipo(otro);
    }

    @Test(expected = IllegalArgumentException.class)
    public void unEquipoSinLaNominaMinimaNoPuedeInscribirse() {
        TorneoInterno t = futbol(TipoTorneo.RECREATIVO, 4);
        t.inscribirEquipo(equipo("Equipo corto", 3));
    }

    @Test(expected = IllegalArgumentException.class)
    public void unJugadorDeEquipoNoPuedeEstarEnDosInscripcionesDelMismoTorneo() {
        TorneoInterno t = futbol(TipoTorneo.RECREATIVO, 4);
        Equipo a = equipo("Equipo A", 8);
        t.inscribirEquipo(a);
        t.inscribirEquipo(a);
    }

    @Test(expected = IllegalStateException.class)
    public void unTorneoDeConjuntoNoRecibeInscripcionesIndividuales() {
        futbol(TipoTorneo.RECREATIVO, 4).inscribirSocio(Fabrica.socio("solo"), null);
    }

    @Test
    public void unSocioSeInscribeEnUnTorneoIndividualConElPuntajeDeSuRanking() {
        TorneoInterno t = tenisRecreativo(8);
        Socio s = jugador(tenis, "Intermedio");
        InscripcionTorneo i = t.inscribirSocio(s, null);
        assertTrue(i.incluye(s));
        assertEquals(1000, i.getPuntajeDesempeno());
    }

    @Test(expected = IllegalArgumentException.class)
    public void elNivelDelSocioDebeCoincidirConElDelTorneo() {
        tenisRecreativo(8).inscribirSocio(jugador(tenis, "Avanzado"), null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void unSocioNoPuedeInscribirseDosVecesEnElMismoTorneo() {
        TorneoInterno t = tenisRecreativo(8);
        Socio s = jugador(tenis, "Intermedio");
        t.inscribirSocio(s, null);
        t.inscribirSocio(s, null);
    }

    @Test
    public void enDoblesSeInscribeUnaParejaQueOcupaUnSoloCupo() {
        TorneoInterno t = padelDobles(4);
        Socio a = jugadorPadel("Principiante"), b = jugadorPadel("Principiante");
        InscripcionTorneo i = t.inscribirSocio(a, b);
        assertTrue(i.incluye(a) && i.incluye(b));
        assertEquals(1, t.getCuposOcupados());
    }

    @Test(expected = IllegalArgumentException.class)
    public void enDoblesLaParejaEsObligatoria() {
        padelDobles(4).inscribirSocio(jugadorPadel("Principiante"), null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void enUnTorneoIndividualNoSeAceptaPareja() {
        tenisRecreativo(8).inscribirSocio(jugador(tenis, "Intermedio"), jugador(tenis, "Intermedio"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void laParejaDebeSerOtraPersona() {
        Socio s = jugadorPadel("Principiante");
        padelDobles(4).inscribirSocio(s, s);
    }

    @Test
    public void unCompetitivoRegistraLaTarifaDeCadaInscripcionYElRecaudo() {
        TorneoInterno t = tenisCompetitivo(8, 30000);
        t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        assertEquals(30000, inscritas(t).get(0).getValorInscripcion(), 0.0);
        assertEquals(60000, t.getTotalRecaudado(), 0.0);
    }

    // ------------------------------------------------------------------ retirarse libremente
    @Test
    public void alRetirarseSeLiberaElCupoYSeConservaElHistorial() {
        TorneoInterno t = tenisCompetitivo(8, 30000);
        InscripcionTorneo a = t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        t.retirar(a);
        assertEquals(EstadoInscripcionTorneo.RETIRADA, a.getEstado());
        assertEquals(1, t.getCuposOcupados());
        assertEquals(7, t.getCuposDisponibles());
        assertEquals(30000, t.getTotalRecaudado(), 0.0);
        assertEquals(2, t.getInscripciones().size());
    }

    @Test
    public void quienSeRetiraPuedeVolverAInscribirseAntesDeQueInicie() {
        TorneoInterno t = tenisRecreativo(8);
        Socio s = jugador(tenis, "Intermedio");
        t.retirar(t.inscribirSocio(s, null));
        assertTrue(t.inscribirSocio(s, null).isActiva());
    }

    @Test(expected = IllegalStateException.class)
    public void unaInscripcionNoSePuedeRetirarDosVeces() {
        TorneoInterno t = tenisRecreativo(8);
        InscripcionTorneo i = t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        t.retirar(i);
        t.retirar(i);
    }

    @Test(expected = IllegalArgumentException.class)
    public void noSePuedeRetirarUnaInscripcionDeOtroTorneo() {
        TorneoInterno t = tenisRecreativo(8);
        TorneoInterno otro = new TorneoInterno("Otro", TipoTorneo.RECREATIVO, tenis, "Intermedio", false, 8, DOMINGO, 0, 1000);
        t.retirar(otro.inscribirSocio(jugador(tenis, "Intermedio"), null));
    }

    @Test
    public void siSeRetiraAlguienUnaPersonaEnListaDeEsperaTomaElCupo() {
        TorneoInterno t = tenisRecreativo(2);
        InscripcionTorneo a = t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        InscripcionTorneo espera = t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        assertTrue(espera.estaEnEspera());
        t.retirar(a);
        assertTrue(espera.isActiva());
        assertTrue(t.getListaEspera().isEmpty());
    }

    // ------------------------------------------------------------------ cupos preferenciales
    @Test
    public void seReservaElVeintePorCientoDeLosCuposRedondeadoHaciaArriba() {
        assertEquals(1, tenisRecreativo(4).getCuposPreferenciales());
        assertEquals(1, new TorneoInterno("c5", TipoTorneo.RECREATIVO, tenis, "Intermedio", false, 5, DOMINGO, 0, 1).getCuposPreferenciales());
        assertEquals(2, new TorneoInterno("c6", TipoTorneo.RECREATIVO, tenis, "Intermedio", false, 6, DOMINGO, 0, 1).getCuposPreferenciales());
        assertEquals(2, new TorneoInterno("c10", TipoTorneo.RECREATIVO, tenis, "Intermedio", false, 10, DOMINGO, 0, 1).getCuposPreferenciales());
        assertEquals(3, new TorneoInterno("c11", TipoTorneo.RECREATIVO, tenis, "Intermedio", false, 11, DOMINGO, 0, 1).getCuposPreferenciales());
    }

    @Test
    public void sinCuposLibresLaInscripcionQuedaEnListaDeEspera() {
        TorneoInterno t = tenisRecreativo(2);
        t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        InscripcionTorneo tarde = t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        assertTrue(tarde.estaEnEspera());
        assertEquals(1, t.getListaEspera().size());
        assertEquals(2, t.getCuposOcupados());
    }

    @Test
    public void elMejorRankingQueLlegaTardeConservaElCupoPreferencial() {
        TorneoInterno t = tenisRecreativo(5);       // 1 cupo preferencial y 4 regulares
        List<InscripcionTorneo> primeros = new ArrayList<>();
        for (int i = 0; i < 5; i++) primeros.add(t.inscribirSocio(jugador(tenis, "Intermedio"), null));
        assertTrue(primeros.get(4).estaEnEspera() || primeros.get(0).isPrioritaria());
        Socio estrella = jugador(tenis, "Intermedio");
        estrella.inscripcionEn(tenis).actualizarRanking(true, 1000);
        InscripcionTorneo mejor = t.inscribirSocio(estrella, null);
        assertTrue(mejor.isActiva());
        assertTrue("El mejor ranking ocupa el cupo preferencial", mejor.isPrioritaria());
        assertEquals(5, t.getCuposOcupados());
        assertEquals(1, t.getListaEspera().size());
    }

    @Test
    public void alIniciarElMejorRankingNoPierdeSuCupoPreferencial() {
        TorneoInterno t = tenisRecreativo(5);
        for (int i = 0; i < 5; i++) t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        Socio estrella = jugador(tenis, "Intermedio");
        estrella.inscripcionEn(tenis).actualizarRanking(true, 1000);
        InscripcionTorneo mejor = t.inscribirSocio(estrella, null);
        llegarAlDiaDelTorneo();
        t.iniciar();
        assertTrue("El cupo preferencial ocupado se conserva", mejor.isActiva());
        assertEquals(5, t.getCuposOcupados());
    }

    @Test
    public void unEquipoConMejorDesempenoTambienUsaElCupoPreferencial() {
        TorneoInterno t = futbol(TipoTorneo.RECREATIVO, 2);
        t.inscribirEquipo(equipo("Equipo uno", 8));
        t.inscribirEquipo(equipo("Equipo dos", 8));
        assertEquals(1, t.getCuposPreferenciales());
        assertEquals(1, prioritarias(t));
    }

    private static int prioritarias(TorneoInterno t) {
        int n = 0;
        for (InscripcionTorneo i : t.getInscripciones()) if (i.isPrioritaria()) n++;
        return n;
    }

    // ------------------------------------------------------------------ empleados
    @Test
    public void unEmpleadoSinTurnoEseDiaSeInscribeGratisEnUnTorneoCompetitivo() {
        TorneoInterno t = tenisCompetitivo(8, 30000);
        InscripcionTorneo i = t.inscribirEmpleado(entrenador("ent1"), null);
        assertTrue(i.isActiva());
        assertTrue(i.incluyeEmpleado());
        assertEquals(0, i.getValorInscripcion(), 0.0);
        assertEquals(0, t.getTotalRecaudado(), 0.0);
    }

    @Test
    public void tambienUnFisioterapeutaPuedeInscribirse() {
        Fisioterapeuta f = new Fisioterapeuta("fisio1", "clave123", "Fisio Uno", "COD-F1");
        sistema.registrarUsuario(f);
        assertTrue(tenisRecreativo(8).inscribirEmpleado(f, null).isActiva());
    }

    @Test
    public void unEmpleadoDeTurnoElDiaDelTorneoNoPuedeInscribirse() {
        TorneoInterno t = new TorneoInterno("Torneo del lunes", TipoTorneo.RECREATIVO, tenis, "Intermedio", false, 8, LUNES, 0, 1000);
        Entrenador e = entrenador("ent2");
        e.agregarTurno(new Turno(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(12, 0)));
        try {
            t.inscribirEmpleado(e, null);
            fail("Debía rechazar al empleado con turno ese día");
        } catch (IllegalStateException esperado) {
            assertEquals(0, t.getCuposOcupados());
        }
    }

    @Test
    public void unEmpleadoConTurnoOtroDiaSiPuedeInscribirse() {
        Entrenador e = entrenador("ent3");
        e.agregarTurno(new Turno(DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(12, 0)));
        TorneoInterno t = new TorneoInterno("Torneo del lunes", TipoTorneo.RECREATIVO, tenis, "Intermedio", false, 8, LUNES, 0, 1000);
        assertTrue(t.inscribirEmpleado(e, null).isActiva());
    }

    @Test(expected = IllegalStateException.class)
    public void losEmpleadosNoSeInscribenEnTorneosDeConjunto() {
        futbol(TipoTorneo.RECREATIVO, 4).inscribirEmpleado(entrenador("ent4"), null);
    }

    @Test
    public void unEmpleadoNoRecibeElPremioEnEfectivoYElPremioPasaAlSiguienteElegible() {
        TorneoInterno t = tenisCompetitivo(4, 20000);
        Socio s1 = jugador(tenis, "Intermedio"), s2 = jugador(tenis, "Intermedio");
        InscripcionTorneo empleado = t.inscribirEmpleado(entrenador("ent5"), null);
        InscripcionTorneo a = t.inscribirSocio(s1, null);
        InscripcionTorneo b = t.inscribirSocio(s2, null);
        llegarAlDiaDelTorneo();
        t.iniciar();
        t.registrarResultado(t.programarEncuentro(empleado, a, DOMINGO.atTime(10, 0), "Cancha 1"), 6, 1);
        t.finalizar(Arrays.asList(empleado, a, b));
        assertEquals(0, empleado.getPremioEfectivo(), 0.0);
        assertEquals(40000, a.getPremioEfectivo(), 0.0);
        assertEquals(Collections.<club.modelo.usuarios.Usuario>singletonList(s1), a.getBeneficiariosPremio());
        assertEquals(0, b.getPremioEfectivo(), 0.0);
    }

    // ------------------------------------------------------------------ externos y estudiantes
    @Test
    public void unEstudianteOExternoSeInscribePorNombreYAfiliacion() {
        TorneoInterno t = tenisRecreativo(8);
        InscripcionTorneo i = t.inscribirExternos("María Gómez", "Universidad de los Andes", Arrays.asList("María Gómez"), 900);
        assertTrue(i.isActiva());
        assertEquals("Universidad de los Andes", i.getAfiliacion());
        assertEquals(900, i.getPuntajeDesempeno());
    }

    @Test
    public void unEquipoExternoNecesitaLaNominaMinimaDelDeporte() {
        TorneoInterno t = futbol(TipoTorneo.RECREATIVO, 4);
        List<String> siete = new ArrayList<>();
        for (int i = 1; i <= 7; i++) siete.add("Jugador " + i);
        assertTrue(t.inscribirExternos("Equipo visitante", "Colegio Nacional", siete, 0).isActiva());
        try {
            t.inscribirExternos("Equipo corto", "Colegio Nacional", siete.subList(0, 3), 0);
            fail("Debía exigir la nómina mínima");
        } catch (IllegalArgumentException esperado) {
            assertEquals(1, t.getCuposOcupados());
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void unTorneoIndividualExigeUnSoloIntegranteExterno() {
        tenisRecreativo(8).inscribirExternos("Pareja", "Colegio", Arrays.asList("Uno", "Dos"), 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void noSeRepiteElNombreDeUnaInscripcionExterna() {
        TorneoInterno t = tenisRecreativo(8);
        t.inscribirExternos("Luis Ruiz", "Colegio", Arrays.asList("Luis Ruiz"), 0);
        t.inscribirExternos("luis ruiz", "Colegio", Arrays.asList("Otro"), 0);
    }

    // ------------------------------------------------------------------ inicio y desarrollo
    @Test(expected = IllegalStateException.class)
    public void unTorneoNoIniciaAntesDeSuFecha() {
        TorneoInterno t = tenisRecreativo(8);
        t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        t.iniciar();
    }

    @Test(expected = IllegalStateException.class)
    public void unTorneoNoIniciaConMenosDeDosInscritos() {
        TorneoInterno t = tenisRecreativo(8);
        t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        llegarAlDiaDelTorneo();
        t.iniciar();
    }

    /** Torneo recreativo en curso con dos jugadores inscritos. */
    private TorneoInterno enCurso(Socio uno, Socio dos) {
        TorneoInterno t = tenisRecreativo(8);
        t.inscribirSocio(uno, null);
        t.inscribirSocio(dos, null);
        llegarAlDiaDelTorneo();
        t.iniciar();
        return t;
    }

    @Test
    public void alIniciarElTorneoPasaAEnCursoYYaNoAdmiteInscripcionesNiRetiros() {
        Socio a = jugador(tenis, "Intermedio"), b = jugador(tenis, "Intermedio");
        TorneoInterno t = enCurso(a, b);
        assertEquals(EstadoTorneo.EN_CURSO, t.getEstado());
        try {
            t.inscribirSocio(jugador(tenis, "Intermedio"), null);
            fail("No debía aceptar inscripciones");
        } catch (IllegalStateException esperado) { /* correcto */ }
        try {
            t.retirar(inscritas(t).get(0));
            fail("No debía permitir retirarse");
        } catch (IllegalStateException esperado) { /* correcto */ }
    }

    @Test
    public void elAdministradorProgramaYRegistraLosEncuentros() {
        TorneoInterno t = enCurso(jugador(tenis, "Intermedio"), jugador(tenis, "Intermedio"));
        InscripcionTorneo a = inscritas(t).get(0), b = inscritas(t).get(1);
        EncuentroTorneo e = t.programarEncuentro(a, b, DOMINGO.atTime(10, 0), "Cancha de tenis 1");
        assertEquals("Pendiente", e.getMarcador());
        assertEquals(1, t.getEncuentrosPendientes().size());
        t.registrarResultado(e, 6, 4);
        assertEquals("6 - 4", e.getMarcador());
        assertSame(a, e.getGanador());
        assertTrue(t.getEncuentrosPendientes().isEmpty());
    }

    @Test(expected = IllegalStateException.class)
    public void noSeProgramanEncuentrosAntesDeIniciar() {
        TorneoInterno t = tenisRecreativo(8);
        InscripcionTorneo a = t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        InscripcionTorneo b = t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        t.programarEncuentro(a, b, DOMINGO.atTime(10, 0), "Cancha 1");
    }

    @Test(expected = IllegalArgumentException.class)
    public void unEncuentroNecesitaDosParticipantesDistintos() {
        TorneoInterno t = enCurso(jugador(tenis, "Intermedio"), jugador(tenis, "Intermedio"));
        t.programarEncuentro(inscritas(t).get(0), inscritas(t).get(0), DOMINGO.atTime(10, 0), "Cancha 1");
    }

    @Test(expected = IllegalArgumentException.class)
    public void unEncuentroNecesitaEscenario() {
        TorneoInterno t = enCurso(jugador(tenis, "Intermedio"), jugador(tenis, "Intermedio"));
        t.programarEncuentro(inscritas(t).get(0), inscritas(t).get(1), DOMINGO.atTime(10, 0), " ");
    }

    @Test(expected = IllegalArgumentException.class)
    public void unEncuentroNoPuedeSerAnteriorALaFechaDelTorneo() {
        TorneoInterno t = enCurso(jugador(tenis, "Intermedio"), jugador(tenis, "Intermedio"));
        t.programarEncuentro(inscritas(t).get(0), inscritas(t).get(1), DOMINGO.minusDays(1).atTime(10, 0), "Cancha 1");
    }

    @Test(expected = IllegalStateException.class)
    public void unParticipanteNoTieneDosEncuentrosALaMismaHora() {
        TorneoInterno t = enCurso(jugador(tenis, "Intermedio"), jugador(tenis, "Intermedio"));
        InscripcionTorneo a = inscritas(t).get(0), b = inscritas(t).get(1);
        t.programarEncuentro(a, b, DOMINGO.atTime(10, 0), "Cancha 1");
        t.programarEncuentro(a, b, DOMINGO.atTime(10, 0), "Cancha 2");
    }

    @Test(expected = IllegalArgumentException.class)
    public void unEncuentroIndividualNoPuedeTerminarEmpatado() {
        TorneoInterno t = enCurso(jugador(tenis, "Intermedio"), jugador(tenis, "Intermedio"));
        t.registrarResultado(t.programarEncuentro(inscritas(t).get(0), inscritas(t).get(1), DOMINGO.atTime(10, 0), "Cancha 1"), 3, 3);
    }

    @Test
    public void enUnDeporteDeConjuntoElEncuentroPuedeTerminarEmpatado() {
        TorneoInterno t = futbol(TipoTorneo.RECREATIVO, 4);
        t.inscribirEquipo(equipo("Equipo A", 8));
        t.inscribirEquipo(equipo("Equipo B", 8));
        llegarAlDiaDelTorneo();
        t.iniciar();
        EncuentroTorneo e = t.programarEncuentro(inscritas(t).get(0), inscritas(t).get(1), DOMINGO.atTime(10, 0), "Cancha de fútbol");
        t.registrarResultado(e, 2, 2);
        assertNull(e.getGanador());
    }

    @Test(expected = IllegalStateException.class)
    public void unEncuentroNoTieneDosResultados() {
        TorneoInterno t = enCurso(jugador(tenis, "Intermedio"), jugador(tenis, "Intermedio"));
        EncuentroTorneo e = t.programarEncuentro(inscritas(t).get(0), inscritas(t).get(1), DOMINGO.atTime(10, 0), "Cancha 1");
        t.registrarResultado(e, 6, 1);
        t.registrarResultado(e, 6, 2);
    }

    @Test(expected = IllegalStateException.class)
    public void noSePuedeFinalizarConEncuentrosPendientes() {
        TorneoInterno t = enCurso(jugador(tenis, "Intermedio"), jugador(tenis, "Intermedio"));
        t.programarEncuentro(inscritas(t).get(0), inscritas(t).get(1), DOMINGO.atTime(10, 0), "Cancha 1");
        t.finalizar(inscritas(t));
    }

    @Test(expected = IllegalArgumentException.class)
    public void elOrdenFinalDebeIncluirATodosLosInscritos() {
        TorneoInterno t = enCurso(jugador(tenis, "Intermedio"), jugador(tenis, "Intermedio"));
        t.finalizar(inscritas(t).subList(0, 1));
    }

    @Test(expected = IllegalStateException.class)
    public void unTorneoFinalizadoNoRecibeMasResultados() {
        TorneoInterno t = enCurso(jugador(tenis, "Intermedio"), jugador(tenis, "Intermedio"));
        EncuentroTorneo e = t.programarEncuentro(inscritas(t).get(0), inscritas(t).get(1), DOMINGO.atTime(10, 0), "Cancha 1");
        t.registrarResultado(e, 6, 1);
        t.finalizar(inscritas(t));
        t.registrarResultado(e, 6, 2);
    }

    // ------------------------------------------------------------------ bono del recreativo y premio del competitivo
    @Test
    public void elGanadorDeUnRecreativoRecibeUnBonoYNadieMas() {
        Socio a = jugador(tenis, "Intermedio"), b = jugador(tenis, "Intermedio");
        TorneoInterno t = enCurso(a, b);
        InscripcionTorneo ia = inscritas(t).get(0), ib = inscritas(t).get(1);
        t.registrarResultado(t.programarEncuentro(ia, ib, DOMINGO.atTime(10, 0), "Cancha 1"), 6, 0);
        t.finalizar(Arrays.asList(ia, ib));
        assertEquals(EstadoTorneo.FINALIZADO, t.getEstado());
        assertEquals(20000, a.getSaldoBonosTorneo(), 0.0);
        assertEquals(0, b.getSaldoBonosTorneo(), 0.0);
        assertEquals(20000, ia.getBonoOtorgado(), 0.0);
        assertEquals(0, ia.getPremioEfectivo(), 0.0);
        assertEquals(1, ia.getPosicionFinal());
        assertEquals(2, ib.getPosicionFinal());
    }

    @Test
    public void unTorneoRecreativoNoEntregaPremioEnEfectivo() {
        Socio a = jugador(tenis, "Intermedio"), b = jugador(tenis, "Intermedio");
        TorneoInterno t = enCurso(a, b);
        t.finalizar(inscritas(t));
        assertEquals(0, t.getTotalRecaudado(), 0.0);
        for (InscripcionTorneo i : t.getInscripciones()) assertEquals(0, i.getPremioEfectivo(), 0.0);
    }

    @Test
    public void ambosIntegrantesDeLaParejaCampeonaRecibenElBono() {
        TorneoInterno t = padelDobles(4);
        Socio a = jugadorPadel("Principiante"), b = jugadorPadel("Principiante");
        Socio c = jugadorPadel("Principiante"), d = jugadorPadel("Principiante");
        InscripcionTorneo p1 = t.inscribirSocio(a, b), p2 = t.inscribirSocio(c, d);
        llegarAlDiaDelTorneo();
        t.iniciar();
        t.registrarResultado(t.programarEncuentro(p1, p2, DOMINGO.atTime(10, 0), "Cancha de pádel"), 6, 3);
        t.finalizar(Arrays.asList(p1, p2));
        assertEquals(15000, a.getSaldoBonosTorneo(), 0.0);
        assertEquals(15000, b.getSaldoBonosTorneo(), 0.0);
        assertEquals(0, c.getSaldoBonosTorneo(), 0.0);
    }

    @Test
    public void elPremioDeUnCompetitivoEsElTotalRecaudadoYLoRecibeElGanador() {
        TorneoInterno t = tenisCompetitivo(4, 25000);
        Socio a = jugador(tenis, "Intermedio"), b = jugador(tenis, "Intermedio"), c = jugador(tenis, "Intermedio");
        InscripcionTorneo ia = t.inscribirSocio(a, null), ib = t.inscribirSocio(b, null), ic = t.inscribirSocio(c, null);
        llegarAlDiaDelTorneo();
        t.iniciar();
        t.registrarResultado(t.programarEncuentro(ia, ib, DOMINGO.atTime(10, 0), "Cancha 1"), 6, 2);
        t.registrarResultado(t.programarEncuentro(ia, ic, DOMINGO.atTime(11, 0), "Cancha 1"), 6, 4);
        t.finalizar(Arrays.asList(ia, ic, ib));
        assertEquals(75000, ia.getPremioEfectivo(), 0.0);
        assertEquals(0, ib.getPremioEfectivo(), 0.0);
        assertEquals(0, a.getSaldoBonosTorneo(), 0.0);
        assertEquals("Un competitivo no entrega bono", 0, ia.getBonoOtorgado(), 0.0);
    }

    @Test
    public void unExternoCampeonRecibeElPremioPeroNoAcumulaBono() {
        TorneoInterno t = new TorneoInterno("Abierto externo", TipoTorneo.COMPETITIVO, tenis, "Intermedio", false, 4, DOMINGO, 10000, 0);
        InscripcionTorneo ext = t.inscribirExternos("Luis Ruiz", "Colegio Nacional", Arrays.asList("Luis Ruiz"), 1200);
        InscripcionTorneo soc = t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        llegarAlDiaDelTorneo();
        t.iniciar();
        t.registrarResultado(t.programarEncuentro(ext, soc, DOMINGO.atTime(10, 0), "Cancha 1"), 6, 1);
        t.finalizar(Arrays.asList(ext, soc));
        assertEquals(20000, ext.getPremioEfectivo(), 0.0);
        assertEquals("Luis Ruiz", ext.resumenBeneficiariosPremio());
    }

    // ------------------------------------------------------------------ consultas e historial
    @Test
    public void elEstadoYElHistorialSePuedenConsultarEnCualquierMomento() {
        Socio a = jugador(tenis, "Intermedio"), b = jugador(tenis, "Intermedio");
        TorneoInterno t = tenisRecreativo(8);
        t.inscribirSocio(a, null);
        t.inscribirSocio(b, null);
        assertTrue(t.historialDetallado().contains(a.getNombre()));
        assertTrue(t.historialDetallado().contains("Sin encuentros registrados"));
        llegarAlDiaDelTorneo();
        t.iniciar();
        EncuentroTorneo e = t.programarEncuentro(inscritas(t).get(0), inscritas(t).get(1), DOMINGO.atTime(10, 0), "Cancha de tenis 1");
        assertEquals(EstadoTorneo.EN_CURSO, t.getEstado());
        assertTrue(t.historialDetallado().contains("Pendiente"));
        t.registrarResultado(e, 6, 3);
        t.finalizar(inscritas(t));
        String h = t.historialDetallado();
        assertEquals(EstadoTorneo.FINALIZADO, t.getEstado());
        assertTrue(h.contains("FINALIZADO"));
        assertTrue(h.contains("posición: 1") && h.contains("posición: 2"));
        assertTrue(h.contains("6 - 3") && h.contains("Cancha de tenis 1"));
        assertTrue(h.contains("bono: $20000"));
    }

    @Test
    public void elHistorialIncluyeElRetiroYElPremioEnEfectivo() {
        TorneoInterno t = tenisCompetitivo(4, 10000);
        InscripcionTorneo retirada = t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        InscripcionTorneo a = t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        InscripcionTorneo b = t.inscribirSocio(jugador(tenis, "Intermedio"), null);
        t.retirar(retirada);
        llegarAlDiaDelTorneo();
        t.iniciar();
        t.registrarResultado(t.programarEncuentro(a, b, DOMINGO.atTime(10, 0), "Cancha 1"), 6, 0);
        t.finalizar(Arrays.asList(a, b));
        String h = t.historialDetallado();
        assertTrue(h.contains("RETIRADA"));
        assertTrue(h.contains("premio efectivo: $20000"));
    }

    // ------------------------------------------------------------------ uso del bono en una compra
    private Map<Producto, Integer> carrito(double precio) {
        ProductoTienda p = new ProductoTienda("Balón torneo " + (++consecutivo), precio, "deporte");
        p.agregarExistencia(new Existencia(10, "tienda"));
        sistema.registrarProducto(p);
        Map<Producto, Integer> m = new LinkedHashMap<>();
        m.put(p, 1);
        return m;
    }

    private Socio socioConBono(double valor) {
        Socio s = Fabrica.registrar(sistema, Fabrica.socio("campeon"));
        s.acumularBonoTorneo(valor);
        return s;
    }

    @Test
    public void elSocioGuardaElBonoYLoUsaEnUnaCompraFutura() {
        Socio s = socioConBono(20000);
        Transaccion t = s.iniciarTransaccion(carrito(50000), "tienda");
        double antes = t.getTotal();
        t.redimirBonoTorneo(20000);
        assertEquals(TipoPromocion.BONO_TORNEO, t.getPromocion());
        assertEquals(antes - 20000, t.getTotal(), 0.001);
        assertEquals("El saldo solo baja al confirmar", 20000, s.getSaldoBonosTorneo(), 0.0);
        t.confirmar();
        assertEquals(0, s.getSaldoBonosTorneo(), 0.0);
        assertEquals(20000, t.getBonoTorneoRedimido(), 0.0);
    }

    @Test
    public void elBonoSePuedeUsarEnVariasComprasHastaAgotarse() {
        Socio s = socioConBono(20000);
        Transaccion primera = s.iniciarTransaccion(carrito(50000), "tienda");
        primera.redimirBonoTorneo(12000);
        primera.confirmar();
        assertEquals(8000, s.getSaldoBonosTorneo(), 0.0);
        Transaccion segunda = s.iniciarTransaccion(carrito(50000), "tienda");
        segunda.redimirBonoTorneo(8000);
        segunda.confirmar();
        assertEquals(0, s.getSaldoBonosTorneo(), 0.0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void noSePuedeRedimirMasQueElSaldoDelBono() {
        socioConBono(20000).iniciarTransaccion(carrito(50000), "tienda").redimirBonoTorneo(25000);
    }

    @Test(expected = IllegalArgumentException.class)
    public void elBonoNoSuperaElTotalDeLaCompra() {
        socioConBono(20000).iniciarTransaccion(carrito(5000), "tienda").redimirBonoTorneo(20000);
    }

    @Test(expected = IllegalStateException.class)
    public void elBonoNoSeAcumulaConOtrosDescuentos() {
        Socio s = socioConBono(20000);
        s.acumularPuntos(5000);
        Transaccion t = s.iniciarTransaccion(carrito(50000), "tienda");
        t.redimirPuntos(1000);
        t.redimirBonoTorneo(10000);
    }

    @Test(expected = IllegalStateException.class)
    public void despuesDelBonoNoSePuedenRedimirPuntos() {
        Socio s = socioConBono(20000);
        s.acumularPuntos(5000);
        Transaccion t = s.iniciarTransaccion(carrito(50000), "tienda");
        t.redimirBonoTorneo(10000);
        t.redimirPuntos(1000);
    }

    @Test(expected = IllegalStateException.class)
    public void elBonoSoloSeRedimeEnTiendaOCafeteria() {
        Transaccion t = socioConBono(20000).iniciarTransaccion(null, "general");
        t.redimirBonoTorneo(1000);
    }

    @Test(expected = IllegalStateException.class)
    public void soloUnSocioPuedeRedimirBonosDeTorneo() {
        Entrenador e = entrenador("ent6");
        e.iniciarTransaccion(carrito(50000), "tienda").redimirBonoTorneo(1000);
    }

    @Test
    public void unBonoGanadoEnUnTorneoSeUsaDeExtremoAExtremo() {
        Socio a = jugador(tenis, "Intermedio"), b = jugador(tenis, "Intermedio");
        TorneoInterno t = enCurso(a, b);
        InscripcionTorneo ia = inscritas(t).get(0), ib = inscritas(t).get(1);
        t.registrarResultado(t.programarEncuentro(ia, ib, DOMINGO.atTime(10, 0), "Cancha 1"), 6, 2);
        t.finalizar(Arrays.asList(ia, ib));
        Transaccion compra = a.iniciarTransaccion(carrito(80000), "tienda");
        double antes = compra.getTotal();
        compra.redimirBonoTorneo(a.getSaldoBonosTorneo());
        compra.confirmar();
        assertEquals(antes - 20000, compra.getTotal(), 0.001);
        assertEquals(0, a.getSaldoBonosTorneo(), 0.0);
    }
}

