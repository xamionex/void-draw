package com.paintedvoid.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** The colors that the player saved, for all worlds. */
final class SavedColors {
    private static final String NAME = "saved_colors", FAVORITE = "*";

    record Saved(int rgb, boolean favorite) {}

    static final List<Saved> ALL = new ArrayList<>();

    private SavedColors() {}

    /** Goes to the front, after the other favorites. Or back behind them. */
    static void toggleFavorite(int index) {
        Saved old = ALL.remove(index);
        int favorites = 0;
        while (favorites < ALL.size() && ALL.get(favorites).favorite) favorites++;
        ALL.add(favorites, new Saved(old.rgb, !old.favorite));
        PersonalOptions.save();
    }

    static void read(Properties saved) {
        ALL.clear();
        for (String one : saved.getProperty(NAME, "").split(",")) {
            boolean favorite = one.startsWith(FAVORITE);
            String rgb = favorite ? one.substring(1) : one;
            if (rgb.matches("[0-9A-Fa-f]{6}")) ALL.add(new Saved(Integer.parseInt(rgb, 16), favorite));
        }
    }

    static void write(Properties saved) {
        saved.setProperty(NAME, String.join(",", ALL.stream().map(s -> (s.favorite ? FAVORITE : "") + String.format("%06X", s.rgb)).toList()));
    }
}
