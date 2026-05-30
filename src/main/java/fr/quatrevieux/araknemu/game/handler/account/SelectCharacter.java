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
 * Copyright (c) 2017-2020 Vincent Quatrevieux
 */

package fr.quatrevieux.araknemu.game.handler.account;

import fr.quatrevieux.araknemu.common.session.SessionLog;
import fr.quatrevieux.araknemu.core.dbal.repository.EntityNotFoundException;
import fr.quatrevieux.araknemu.core.network.exception.CloseWithPacket;
import fr.quatrevieux.araknemu.game.GameConfiguration;
import fr.quatrevieux.araknemu.game.account.AccountCharacter;
import fr.quatrevieux.araknemu.game.account.CharactersService;
import fr.quatrevieux.araknemu.game.account.GameAccount;
import fr.quatrevieux.araknemu.game.handler.AbstractLoggedPacketHandler;
import fr.quatrevieux.araknemu.game.hero.HeroGroup;
import fr.quatrevieux.araknemu.game.player.GamePlayer;
import fr.quatrevieux.araknemu.game.player.PlayerService;
import fr.quatrevieux.araknemu.game.player.event.GameJoined;
import fr.quatrevieux.araknemu.network.game.GameSession;
import fr.quatrevieux.araknemu.network.game.in.account.ChoosePlayingCharacter;
import fr.quatrevieux.araknemu.network.game.out.account.CharacterSelected;
import fr.quatrevieux.araknemu.network.game.out.account.CharacterSelectionError;
import fr.quatrevieux.araknemu.network.game.out.info.Error;
import fr.quatrevieux.araknemu.network.game.out.info.Information;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Handle character select for entering game
 */
public final class SelectCharacter extends AbstractLoggedPacketHandler<ChoosePlayingCharacter> {
    private final PlayerService service;
    private final CharactersService charactersService;
    private final GameConfiguration configuration;

    public SelectCharacter(PlayerService service, CharactersService charactersService, GameConfiguration configuration) {
        this.service = service;
        this.charactersService = charactersService;
        this.configuration = configuration;
    }

    @Override
    public void handle(GameSession session, GameAccount account, ChoosePlayingCharacter packet) {
        final GamePlayer player;

        synchronized (session) {
            if (session.player() != null) {
                throw new CloseWithPacket(new CharacterSelectionError());
            }

            try {
                int id = packet.id();

                // Contournement bug client (id "NaN" -> sentinel negatif) :
                // on selectionne automatiquement le 1er personnage du compte.
                if (id < 0) {
                    final List<AccountCharacter> characters = charactersService.list(account);
                    if (characters.isEmpty()) {
                        throw new CloseWithPacket(new CharacterSelectionError());
                    }
                    id = characters.get(0).id();
                }

                player = service.load(session, account, id);
                player.register(session);

                // Mode héros : le perso sélectionné devient le leader du groupe
                // de héros de la session. Groupe de 1 = comportement actuel.
                session.get(HeroGroup.Key.INSTANCE).add(player);
            } catch (EntityNotFoundException e) {
                throw new CloseWithPacket(new CharacterSelectionError());
            }
        }

        session.send(new CharacterSelected(player));
        player.dispatch(new GameJoined());
        session.log().ifPresent(log -> log.setPlayerId(player.id()));

        session.send(Error.welcome());
        session.log().flatMap(SessionLog::last).ifPresent(log -> session.send(Information.lastLogin(LocalDateTime.ofInstant(log.startDate(), configuration.timezone()), log.ipAddress())));
        session.send(Information.currentIpAddress(session.channel().address().getAddress().getHostAddress()));
    }

    @Override
    public Class<ChoosePlayingCharacter> packet() {
        return ChoosePlayingCharacter.class;
    }
}
