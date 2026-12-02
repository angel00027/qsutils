package org.qs.qsutils.holomenu;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.data.renderer.ModelRenderer;
import kr.toxicity.model.api.tracker.DummyTracker;
import kr.toxicity.model.api.tracker.ModelScaler;
import kr.toxicity.model.api.tracker.Tracker;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Modelos de BetterModel dentro de un menú 3D. Todas las llamadas a su API están aquí
 * para que el resto del plugin cargue aunque BetterModel no esté instalado.
 */
final class HoloModelBridge {

    private HoloModelBridge() {
    }

    static boolean exists(String model) {
        return BetterModel.modelOrNull(model) != null;
    }

    /**
     * Muestra el modelo solo a ese jugador.
     * @param maxHeight alto disponible en bloques (el modelo se encoge para caber)
     * @return el tracker, o null si el modelo no existe
     */
    static Object spawn(Player p, Location loc, String model, String animation, double maxHeight, double userScale) {
        ModelRenderer r = BetterModel.modelOrNull(model);
        if (r == null) return null;
        DummyTracker t = r.create(BukkitAdapter.adapt(loc));
        double h = t.height();
        double fit = h > 0.1 && h > maxHeight ? maxHeight / h : 1.0;
        t.scaler(ModelScaler.value((float) Math.max(0.05, Math.min(8, fit * userScale))));
        if (animation != null && !animation.isBlank()) {
            t.animate(animation);
        } else if (r.animation("idle").isPresent()) {
            t.animate("idle");
        }
        t.spawn(BukkitAdapter.adapt(p));
        return t;
    }

    /** Crea el modelo sin enseñárselo a nadie, lo mide y lo cierra. */
    static String probe(Location loc, String model, String animation, double maxHeight, double userScale) {
        ModelRenderer r = BetterModel.modelOrNull(model);
        if (r == null) {
            java.util.List<String> near = BetterModel.modelKeys().stream()
                    .filter(k -> k.contains(model) || model.contains(k)).limit(5).toList();
            return "FALLA, no existe en BetterModel (" + BetterModel.modelKeys().size() + " modelos cargados"
                    + (near.isEmpty() ? "" : "; parecidos: " + near) + ")";
        }
        DummyTracker t = r.create(BukkitAdapter.adapt(loc));
        try {
            double h = t.height();
            double fit = h > 0.1 && h > maxHeight ? maxHeight / h : 1.0;
            float scale = (float) Math.max(0.05, Math.min(8, fit * userScale));
            t.scaler(ModelScaler.value(scale));
            String anim = animation != null && !animation.isBlank() ? animation
                    : (r.animation("idle").isPresent() ? "idle" : null);
            String animInfo = anim == null ? "sin animación (no tiene 'idle')"
                    : "animación " + anim + (t.animate(anim) ? " OK" : " NO EXISTE");
            Location l2 = loc.clone();
            l2.setYaw(90);
            t.location(BukkitAdapter.adapt(l2));
            return "OK, alto " + String.format(java.util.Locale.ROOT, "%.2f", h) + ", escala "
                    + String.format(java.util.Locale.ROOT, "%.2f", scale) + ", " + animInfo
                    + ", animaciones " + r.animations().keySet()
                    + ", jugadores que lo ven: " + t.playerCount();
        } finally {
            t.close();
        }
    }

    /** Reproduce una animación una vez (luego vuelve a la que tenía). */
    static boolean playOnce(Object tracker, String animation) {
        return ((DummyTracker) tracker).animate(animation,
                kr.toxicity.model.api.animation.AnimationModifier.DEFAULT_WITH_PLAY_ONCE);
    }

    static void move(Object tracker, Location loc) {
        ((DummyTracker) tracker).location(BukkitAdapter.adapt(loc));
    }

    static void close(Object tracker) {
        ((Tracker) tracker).close();
    }
}
