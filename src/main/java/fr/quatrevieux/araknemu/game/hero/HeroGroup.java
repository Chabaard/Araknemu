/*
 * This file is part of Araknemu.
 *
 * Araknemu is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Araknemu is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Araknemu.  If not, see <https://www.gnu.org/licenses/>.
 *
 * Copyright (c) 2017-2024 Vincent Quatrevieux
 */

package fr.quatrevieux.araknemu.game.hero;

import fr.quatrevieux.araknemu.game.player.GamePlayer;
import fr.quatrevieux.araknemu.network.game.SessionAttachmentKey;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Groupe de "héros" contrôlés par une même session de jeu (mode héros).
 *
 * <p>Un groupe contient N personnages chargés sous une même {@link
 * fr.quatrevieux.araknemu.network.game.GameSession}, avec UN personnage
 * "actif" (le leader, celui que le client voit/pilote). Les autres sont des
 * suiveurs autonomes côté serveur.
 *
 * <p>Sprint 1 — étape 1 : structure de données seule (squelette). Tant que le
 * groupe ne contient qu'un personnage, le comportement reste identique à
 * l'existant. Il s'attache à une session sans toucher au cœur, via
 * {@code session.get(HeroGroup.Key.INSTANCE)}.
 *
 * @see docs/HERO-MODE-PLAN.md
 */
public final class HeroGroup {
    private final List<GamePlayer> heroes = new ArrayList<>();
    private int activeIndex = 0;

    /**
     * Ajoute un héros au groupe.
     * Le premier ajouté devient l'actif par défaut.
     */
    public void add(GamePlayer hero) {
        heroes.add(hero);
    }

    /**
     * Retire un héros du groupe, en gardant un index actif cohérent.
     */
    public void remove(GamePlayer hero) {
        final int index = heroes.indexOf(hero);

        if (index < 0) {
            return;
        }

        heroes.remove(index);

        if (activeIndex >= heroes.size()) {
            activeIndex = Math.max(0, heroes.size() - 1);
        } else if (index < activeIndex) {
            activeIndex--;
        }
    }

    /**
     * Le héros actif (leader), ou null si le groupe est vide.
     */
    public @Nullable GamePlayer active() {
        return heroes.isEmpty() ? null : heroes.get(activeIndex);
    }

    /**
     * Définit le héros actif.
     *
     * @return true si le héros appartient au groupe, false sinon
     */
    public boolean setActive(GamePlayer hero) {
        final int index = heroes.indexOf(hero);

        if (index < 0) {
            return false;
        }

        activeIndex = index;

        return true;
    }

    /**
     * Tous les héros du groupe (vue non modifiable, ordre d'ajout).
     */
    public List<GamePlayer> all() {
        return Collections.unmodifiableList(heroes);
    }

    /**
     * Nombre de héros dans le groupe.
     */
    public int size() {
        return heroes.size();
    }

    /**
     * True si le groupe contrôle plusieurs personnages (mode héros effectif).
     */
    public boolean isMulti() {
        return heroes.size() > 1;
    }

    /**
     * Clé d'attachement du groupe à une {@link
     * fr.quatrevieux.araknemu.network.game.GameSession}.
     *
     * <p>Usage : {@code session.get(HeroGroup.Key.INSTANCE)} — le groupe est
     * créé automatiquement au premier accès.
     */
    public static final class Key implements SessionAttachmentKey<HeroGroup> {
        public static final Key INSTANCE = new Key();

        private Key() {}

        @Override
        public @NonNull HeroGroup initialize() {
            return new HeroGroup();
        }
    }
}
