package dev.lilkuzco.missileprogram.missile;

import dev.lilkuzco.kinetics.ballistics.Dispersion;
import dev.lilkuzco.kinetics.constants.Constants;
import dev.lilkuzco.kinetics.event.KineticEvent;
import dev.lilkuzco.kinetics.fabric.KineticsMod;
import dev.lilkuzco.kinetics.fabric.KineticsService;
import dev.lilkuzco.kinetics.guidance.Target;
import dev.lilkuzco.kinetics.math.Vec3;
import dev.lilkuzco.kinetics.phase.FlightDirector;
import dev.lilkuzco.kinetics.profile.Profile;
import dev.lilkuzco.missileprogram.MissileProgram;
import dev.lilkuzco.missileprogram.warhead.AreaStrike;
import dev.lilkuzco.missileprogram.warhead.Warhead;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Owns every missile in the air.
 *
 * <p><b>This is the piece CLAUDE.md rule 7 is about.</b> A missile's authoritative state lives
 * here and in the kinetics service, both driven by {@code END_SERVER_TICK}. Nothing about a flight
 * is resolved from {@code MissileEntity.tick()}, and the reason is written into that rule three
 * separate times: a rocket insertion, a capsule recovery and a lunar base all silently produced
 * nothing because they hung off a tick that does not run for unloaded chunks. A missile flies over
 * terrain nobody is standing on almost by definition. The entity is a <em>view</em>; if it never
 * ticks, the only thing lost is the smoke trail.
 */
public final class LaunchTracker {

    /** The most recently resolved impact, retained so integration tests can assert accuracy. */
    public record ImpactResult(
            String bodyId,
            Vec3 commanded,
            Vec3 aimPoint,
            Vec3 position,
            double missCommanded,
            double missAimed) {}

    /** One missile in the air. Everything needed to resolve it without consulting the entity. */
    public record Flight(
            String bodyId,
            Warhead warhead,
            LauncherClass launcher,
            boolean guided,
            ResourceKey<Level> dimension,
            Vec3 origin,
            /** Where the player pointed. The number that matters when judging a shot. */
            Vec3 commanded,
            /** Where the missile actually aims, after dispersion. What the seeker tracks. */
            Vec3 aimPoint,
            long launchedAtTick,
            /** The view entity's id, or -1 if it could not be spawned. */
            int viewId) {}

    private static final Map<String, Flight> FLIGHTS = new LinkedHashMap<>();

    /** Written on the server tick and read by the integrated client test in the same JVM. */
    private static volatile ImpactResult lastImpact;

    /** Monotonic shot counter. Feeds kinetics' dispersion so two shots never share a draw. */
    private static long shotIndex;

    /** The service we last attached our impact listener to, so we attach exactly once per world. */
    private static KineticsService attachedTo;

    private LaunchTracker() {}

    public static void register() {
        // Registered once, at mod init. This is the hook kinetics gained in 0.1.5; before it
        // existed, Mission.GUIDED could not reach its terminal phase from outside that repo.
        KineticsMod.addTargetProvider(LaunchTracker::targetFor);
        ServerTickEvents.END_SERVER_TICK.register(LaunchTracker::tick);
    }

    // ---- what a missile is aimed at --------------------------------------

    /**
     * The target for a body, or null if the body is not ours.
     *
     * <p>Every missile in this mod is aimed at a fixed point on the ground, so the target is
     * stationary and its signature is irrelevant — but it must exist, because a guided body with
     * a null target gets no seeker fix, no PN and no loft blend.
     */
    private static Target targetFor(String bodyId) {
        Flight flight = FLIGHTS.get(bodyId);
        if (flight == null) return null;
        return Target.stationary(bodyId + ":aimpoint", flight.aimPoint());
    }

    // ---- firing -----------------------------------------------------------

    /** What a launch attempt produced. */
    public record Result(boolean launched, String detail, String bodyId, Vec3 aimPoint) {
        public static Result refused(String why) { return new Result(false, why, null, null); }
    }

    /**
     * Put a missile in the air.
     *
     * <p>The aim point is dispersed by the profile's CEP before flight, using kinetics'
     * {@link Dispersion} — seeded from the world seed and the shot index, so the same shot from
     * the same world always scatters the same way and a replay is reproducible.
     */
    public static Result launch(ServerLevel level, Vec3 origin, Vec3 aimPoint,
                                Warhead warhead, LauncherClass launcher, boolean guided) {
        KineticsService service = KineticsMod.service();
        if (service == null) return Result.refused("the kinetics service is not up yet");

        String refusal = launcher.refusalFor(warhead);
        if (refusal != null) return Result.refused(refusal);

        Constants k = Constants.get();
        long shot = shotIndex++;
        String bodyId = MissileProgram.MOD_ID + ":shot_" + shot;

        // Solve the shot BEFORE dispersing it: the firing solution is what the launcher's crew
        // computed, and the dispersion is the error they could not have known about.
        var env = service.environmentOf(level.dimension());
        if (env == null) return Result.refused("kinetics does not know this dimension");

        FiringSolver.Solution solution = FiringSolver.solve(env, k, warhead, launcher,
                origin, aimPoint);
        if (!solution.achievable()) return Result.refused(solution.note());

        double downrange = Math.hypot(aimPoint.x() - origin.x(), aimPoint.z() - origin.z());
        Profile profile = MissileSpec.build(bodyId, warhead, launcher, guided,
                solution.requiredDeltaV(), k);

        // Scatter the aim point, not the missile. Dispersion is a property of the shot, drawn
        // once here rather than nudged every tick, which is what keeps a flight reproducible.
        Vec3 dispersed = new Dispersion(k).disperseAimPoint(
                origin, aimPoint, profile.cep(), level.getSeed(), shot);

        // Leave the rail already pointed along the firing solution. Launching straight up and
        // letting guidance turn 90 degrees spends most of a short shot's propellant on the turn:
        // 200-block shots landed at 45 until this changed. At 45 degrees it is still a steep,
        // visibly vertical-ish climb, so the launch beat survives.
        Vec3 railKick = FiringSolver.railVelocity(origin, dispersed, solution);

        // The view. Spawned before the body so a failure to spawn it cannot leave a live
        // missile with a dangling entity id; a view that fails to appear costs the smoke trail
        // and nothing else.
        MissileEntity view = new MissileEntity(level);
        view.setPos(origin.x(), origin.y(), origin.z());
        view.aimAlong(railKick.x(), railKick.y(), railKick.z());
        int viewId = level.addFreshEntity(view) ? view.getId() : -1;

        Flight flight = new Flight(bodyId, warhead, launcher, guided, level.dimension(),
                origin, aimPoint, dispersed, level.getGameTime(), viewId);
        FLIGHTS.put(bodyId, flight);

        KineticsService.Handle handle = service.spawn(bodyId, profile, level.dimension(),
                origin, railKick, FlightDirector.Mission.GUIDED);
        if (handle == null) {
            FLIGHTS.remove(bodyId);
            view.discard();
            return Result.refused("kinetics does not know this dimension");
        }

        // NO LOFT PROFILE, deliberately.
        //
        // kinetics' LoftProfile adds an upward acceleration bias during the climb, and it is the
        // right tool for a missile guided the whole way to a target it has to reach over the
        // horizon. Here it is the wrong one, because FiringSolver has ALREADY chosen a 45-degree
        // lofted arc and sized the propellant for exactly that arc. Adding the bias on top is a
        // second loft the firing solution does not know about, and it showed: with it applied,
        // identical 800-block shots from a rail launcher and a silo - same 79 m/s burnout, same
        // 35 m burnout altitude - landed 120 blocks apart. Without it they agree.
        //
        // Two things steering the same trajectory, only one of which the fuel budget accounts
        // for, is the bug. The arc belongs to the solver; guidance corrects it, not competes.

        MissileProgram.LOG.info(
                "launch {}: {} from {} aimed at {} (dispersed {} blocks, cep {}), mass {} kg, {}",
                bodyId, warhead.id(), launcher.id(),
                String.format("%.0f,%.0f,%.0f", aimPoint.x(), aimPoint.y(), aimPoint.z()),
                String.format("%.1f", aimPoint.sub(dispersed).length()),
                String.format("%.1f", profile.cep()),
                String.format("%.0f", profile.wetMass()),
                solution.note());

        return new Result(true, "away", bodyId, dispersed);
    }

    // ---- the tick ---------------------------------------------------------

    private static void tick(MinecraftServer server) {
        LAST_SERVER = server;
        KineticsService service = KineticsMod.service();
        if (service == null) {
            attachedTo = null;
            return;
        }

        // The service is rebuilt on every server start and there is no event announcing it, so
        // the listener is attached by identity check rather than once at init. Attaching twice
        // would resolve every impact twice, which is two craters and double damage.
        if (attachedTo != service) {
            service.addListener(LaunchTracker::onKineticEvent);
            attachedTo = service;
            MissileProgram.LOG.info("attached to the kinetics service");
        }

        syncViews(server, service);
    }

    /**
     * Drag the view entities to wherever kinetics says their bodies are, and lay a smoke trail.
     *
     * <p>The direction of this data flow is the whole architecture in one method: state moves from
     * the physics to the picture, every tick, and never back. If the picture is missing — no
     * entity, unloaded chunk, nobody watching — the loop simply does less work and the flight is
     * entirely unaffected.
     */
    private static void syncViews(MinecraftServer server, KineticsService service) {
        if (FLIGHTS.isEmpty()) return;

        for (Flight flight : List.copyOf(FLIGHTS.values())) {
            KineticsService.Handle handle = service.handle(flight.bodyId());
            if (handle == null) continue;

            ServerLevel level = server.getLevel(flight.dimension());
            if (level == null) continue;

            var state = handle.state();
            Vec3 p = state.position();
            Vec3 v = state.velocity();

            if (flight.viewId() >= 0
                    && level.getEntity(flight.viewId()) instanceof MissileEntity view) {
                view.setPos(p.x(), p.y(), p.z());
                view.aimAlong(v.x(), v.y(), v.z());
                view.setBurning(state.phase().isPowered() && state.stageFuel() > 0.0);
            }

            // The trail. Emitted from the BODY's position rather than the entity's, so it is
            // correct even when there is no entity to read it from.
            //
            // Sized for the 18-block Minuteman since 0.1.1. Two smoke and three flame a tick were
            // drawn for a 1.6-block cube and vanished behind the real missile from 30 blocks
            // away. The spread is the radius of the aft skirt, so the plume is as wide as the
            // nozzle end it comes out of.
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,
                    p.x(), p.y(), p.z(), 6, 0.5, 0.5, 0.5, 0.02);
            if (state.phase().isPowered() && state.stageFuel() > 0.0) {
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME,
                        p.x(), p.y(), p.z(), 12, 0.45, 0.45, 0.45, 0.04);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                        p.x(), p.y(), p.z(), 4, 0.4, 0.4, 0.4, 0.03);
            }
        }
    }

    private static void onKineticEvent(KineticEvent event) {
        switch (event) {
            case KineticEvent.Impact impact -> detonate(impact.bodyId(), impact.position(),
                    "impact");
            case KineticEvent.Proximity proximity -> detonate(proximity.bodyId(),
                    proximity.position(), String.format("proximity fuse at %.1f m",
                            proximity.missDistance()));
            case KineticEvent.PhaseChange change -> {
                if (FLIGHTS.containsKey(change.bodyId())) {
                    MissileProgram.LOG.info("{}: {} -> {} ({})", change.bodyId(),
                            change.from(), change.to(), change.reason());
                }
            }
            default -> { }
        }
    }

    private static void detonate(String bodyId, Vec3 position, String cause) {
        Flight flight = FLIGHTS.remove(bodyId);
        if (flight == null) return;

        MinecraftServer server = LAST_SERVER;
        if (server == null) return;
        ServerLevel level = server.getLevel(flight.dimension());
        if (level == null) return;

        // The body is gone, so the picture of it goes too. Until 0.1.1 the view was left lying
        // at the impact point: at 1.6 blocks nobody noticed a missile in the crater, at 18 the
        // first impact photograph did.
        if (flight.viewId() >= 0
                && level.getEntity(flight.viewId()) instanceof MissileEntity view) {
            view.discard();
        }

        // Two misses, and the first is the one that matters. Distance from where the PLAYER
        // pointed is the shot's accuracy; distance from the dispersed aim point only says whether
        // guidance flew to the point it was given, which it very nearly always does.
        double missCommanded = Math.hypot(position.x() - flight.commanded().x(),
                position.z() - flight.commanded().z());
        double missAimed = Math.hypot(position.x() - flight.aimPoint().x(),
                position.z() - flight.aimPoint().z());
        lastImpact = new ImpactResult(bodyId, flight.commanded(), flight.aimPoint(), position,
                missCommanded, missAimed);
        MissileProgram.LOG.info(
                "{} detonating: {} at {} - {} blocks from target, {} from the dispersed aim point",
                bodyId, cause,
                String.format("%.0f,%.0f,%.0f", position.x(), position.y(), position.z()),
                String.format("%.1f", missCommanded), String.format("%.1f", missAimed));

        AreaStrike.resolve(level, new net.minecraft.world.phys.Vec3(
                position.x(), position.y(), position.z()), flight.warhead());
    }

    /**
     * The running server.
     *
     * <p>Kinetics' event sink carries no server handle — deliberately, since the event hierarchy
     * is sealed and stays free of Minecraft types — so the consumer has to hold one. It is set
     * every tick rather than at start-up so it cannot outlive the server it points at.
     */
    private static volatile MinecraftServer LAST_SERVER;

    // ---- inspection -------------------------------------------------------

    public static List<Flight> inFlight() {
        return new ArrayList<>(FLIGHTS.values());
    }

    public static Flight flight(String bodyId) {
        return FLIGHTS.get(bodyId);
    }

    /** The latest completed impact, or {@code null} before any missile has landed. */
    public static ImpactResult lastImpact() {
        return lastImpact;
    }

    /** Clear retained measurement state before an integration-test launch. */
    public static void clearLastImpact() {
        lastImpact = null;
    }
}
