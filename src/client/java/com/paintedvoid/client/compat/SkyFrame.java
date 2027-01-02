package com.paintedvoid.client.compat;

//? if >=26.3
import com.mojang.renderpearl.api.commands.RenderPass;

/** Mixed into the features of a frame, so the mobs that look like the sky can be drawn before everything else. Before 26.2, see SkyMobs. */
public interface SkyFrame {
    //? if >=26.3 {
    void paintedvoid$drawSkyMobs(RenderPass renderPass);
    //?} else
    /*void paintedvoid$drawSkyMobs();*/
}
