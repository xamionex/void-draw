package com.paintedvoid.client;

import com.mojang.renderpearl.api.commands.RenderPass;

/** Mixed into the features of a frame, so the mobs that look like the sky can be drawn before everything else. */
public interface SkyFrame {
    void paintedvoid$drawSkyMobs(RenderPass renderPass);
}
