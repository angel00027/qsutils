package org.qs.qsutils.holomenu;

import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.entity.Dummy;
import com.ticxo.modelengine.api.entity.Hitbox;
import com.ticxo.modelengine.api.generator.blueprint.ModelBlueprint;
import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.model.ModeledEntity;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Locale;

/**
 * Modelos de ModelEngine (R4) dentro de un menú 3D. Igual que {@link HoloModelBridge}: todas las
 * llamadas a ModelEngine están aquí para que qsutils cargue aunque no esté instalado.
 * El modelo va sobre un "Dummy" (entidad virtual sin entidad real) que solo ve el jugador del menú.
 */
final class HoloMegBridge {

    /** Lo que se guarda en la sesión. Campos Object para no cargar clases de ModelEngine al comprobar el tipo. */
    static final class Handle {
        final Object modeled;
        final Object dummy;

        Handle(Object modeled, Object dummy) {
            this.modeled = modeled;
            this.dummy = dummy;
        }
    }

    private HoloMegBridge() {
    }

    static boolean exists(String model) {
        return ModelEngineAPI.getBlueprint(model) != null;
    }

    static Handle spawn(Player p, Location loc, String model, String animation, double maxHeight, double userScale) {
        ModelBlueprint bp = ModelEngineAPI.getBlueprint(model);
        if (bp == null) return null;

        Dummy<?> dummy = new Dummy<>();
        dummy.setDetectingPlayers(false);   // nadie lo ve salvo los que forcemos
        dummy.setLocation(loc);
        dummy.setYBodyRot(loc.getYaw());
        dummy.setYHeadRot(loc.getYaw());

        ModeledEntity me = ModelEngineAPI.createModeledEntity(dummy);
        ActiveModel am = ModelEngineAPI.createActiveModel(bp);
        am.setScale(scale(bp, maxHeight, userScale));
        me.addModel(am, true);
        me.setBaseEntityVisible(false);
        play(am, bp, animation);

        dummy.setForceViewing(p, true);
        return new Handle(me, dummy);
    }

    /** Crea el modelo sin enseñarlo, lo mide y lo quita. Para /holomenu probar. */
    static String probe(String model, String animation, double maxHeight, double userScale) {
        ModelBlueprint bp = ModelEngineAPI.getBlueprint(model);
        if (bp == null) {
            java.util.List<String> near = new java.util.ArrayList<>();
            try {
                for (String k : ModelEngineAPI.getAPI().getModelRegistry().getOrderedId()) {
                    if ((k.contains(model) || model.contains(k)) && near.size() < 5) near.add(k);
                }
            } catch (Throwable ignored) {
            }
            return "FALLA, no existe en ModelEngine" + (near.isEmpty() ? "" : " (parecidos: " + near + ")");
        }
        Hitbox hb = bp.getMainHitbox();
        double h = hb == null ? 0 : hb.getHeight();
        String anim = animation != null && !animation.isBlank() ? animation
                : (bp.getAnimations().containsKey("idle") ? "idle" : null);
        String animInfo = anim == null ? "sin animación (no tiene 'idle')"
                : "animación " + anim + (bp.getAnimations().containsKey(anim) ? " OK" : " NO EXISTE");
        return "OK (ModelEngine), alto " + String.format(Locale.ROOT, "%.2f", h)
                + ", escala " + String.format(Locale.ROOT, "%.2f", scale(bp, maxHeight, userScale))
                + ", " + animInfo + ", animaciones " + bp.getAnimations().keySet();
    }

    /** Reproduce una animación una vez en todos los modelos de la entidad. */
    static boolean playOnce(Handle h, String animation) {
        boolean ok = false;
        for (ActiveModel am : ((ModeledEntity) h.modeled).getModels().values()) {
            if (!am.getBlueprint().getAnimations().containsKey(animation)) continue;
            am.getAnimationHandler().playAnimation(animation, 0.1, 0.2, 1.0, true);
            ok = true;
        }
        return ok;
    }

    static void move(Handle h, Location loc) {
        Dummy<?> d = (Dummy<?>) h.dummy;
        d.setLocation(loc);
        d.setYBodyRot(loc.getYaw());
        d.setYHeadRot(loc.getYaw());
    }

    static void close(Handle h) {
        try {
            ((ModeledEntity) h.modeled).destroy();
        } finally {
            Dummy<?> d = (Dummy<?>) h.dummy;
            d.setRemoved(true);
            ModelEngineAPI.removeModeledEntity(d.getUUID());
        }
    }

    private static double scale(ModelBlueprint bp, double maxHeight, double userScale) {
        Hitbox hb = bp.getMainHitbox();
        double h = hb == null ? 0 : hb.getHeight();
        double fit = h > 0.1 && h > maxHeight ? maxHeight / h : 1.0;
        return Math.max(0.05, Math.min(8, fit * userScale));
    }

    private static void play(ActiveModel am, ModelBlueprint bp, String animation) {
        String anim = animation != null && !animation.isBlank() ? animation
                : (bp.getAnimations().containsKey("idle") ? "idle" : null);
        if (anim == null) return;
        try {
            am.getAnimationHandler().playAnimation(anim, 0.2, 0.2, 1.0, true);
        } catch (Throwable ignored) {
        }
    }
}
