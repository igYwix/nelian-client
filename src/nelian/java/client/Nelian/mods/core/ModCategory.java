package client.Nelian.mods.core;

/**
 * Mod kategorileri. Overlay'deki "VISUALS" filtresi eskisi gibi HUD olmayan her seyi gosterir,
 * ileride sidebar'a PvP / Player / Misc de ekleyebilirsin diye hepsi simdiden burada.
 */
public enum ModCategory {
    PVP, HUD, VISUALS, PLAYER, MISC,
    /** Sky, weather, light, dropped items and particles; the "World" filter of the Mods tab. */
    WORLD,
    /** Performance options; listed only on the overlay's "Optimizations" tab. */
    OPTIMIZATION,
    /** Camera and mouse look; listed only on the overlay's "Camera" tab. */
    CAMERA,
    /** What the client shares online (badge, cosmetics); listed only on the overlay's "Network" tab. */
    NETWORK
}