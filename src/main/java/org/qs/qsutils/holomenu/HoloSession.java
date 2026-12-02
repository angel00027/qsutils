package org.qs.qsutils.holomenu;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Estado de un menú 3D abierto para un jugador. */
final class HoloSession {

    final Player player;
    HoloMenu menu;
    int page;
    List<List<HoloMenu.Button>> pages = new ArrayList<>();

    // Geometría (fija desde que se abre)
    World world;
    Location origin;      // posición del jugador al abrir
    Vector center;        // centro del panel
    double baseY;         // altura del centro al abrir (se sube si el panel tocaría el suelo)
    Vector right;         // eje horizontal del panel (derecha del jugador)
    Vector normal;        // normal del panel, apunta hacia el jugador
    float yaw;            // yaw de las entidades (miran al jugador)

    // Entidades
    final List<Display> staticEntities = new ArrayList<>();
    final List<Display> dynamicEntities = new ArrayList<>();
    Interaction clicker;

    // Vista previa (panel lateral con un mob o un modelo)
    final List<Display> previewEntities = new ArrayList<>();
    org.bukkit.entity.Entity previewMob;
    Object previewModel;          // tracker de BetterModel
    Location previewLoc;          // pies del mob / modelo
    HoloMenu previewMenu;         // menú para el que se dibujó
    HoloPreview preview;
    boolean previewPanel;
    double previewAngle;
    double previewZoom = 1;   // botones + / - de la vista previa
    boolean previewPaused;    // se giró a mano: deja de girar sola

    // Botones interactivos
    final List<Hit> hits = new ArrayList<>();
    Hit hovered;

    final Deque<String[]> history = new ArrayDeque<>();
    int openedTick;
    int lastActionbarTick;
    int lastClickTick = -100;
    int lastLiveTick;
    boolean closed;

    HoloSession(Player player) {
        this.player = player;
    }

    /** Zona clicable dentro del panel (coordenadas locales u=derecha, v=arriba). */
    static final class Hit {
        double u, v, w, h;
        HoloMenu.Button button;   // botón de contenido (o null)
        String system;            // prev / next / close / back (o null)
        boolean disabled;
        String tooltip;
        final List<TextDisplay> fill = new ArrayList<>();
        final List<TextDisplay> border = new ArrayList<>();
        ItemDisplay icon;
        Transformation iconNormal;
        net.kyori.adventure.text.Component tooltipC;
        boolean dim;

        // texto del botón (para actualizarlo sin reconstruir)
        TextDisplay label;
        double labelScale, labelMaxW;
        String labelRaw;

        // botón "live" (estado de kit / caja / mascota)
        String live;
        String liveSig;

        boolean contains(double pu, double pv) {
            return Math.abs(pu - u) <= w / 2 && Math.abs(pv - v) <= h / 2;
        }
    }
}
