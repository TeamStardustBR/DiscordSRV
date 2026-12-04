/*
 * DiscordSRV - https://github.com/DiscordSRV/DiscordSRV
 *
 * Copyright (C) 2016 - 2024 Austin "Scarsz" Shapiro
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public
 * License along with this program.  If not, see
 * <http://www.gnu.org/licenses/gpl-3.0.html>.
 */

package github.scarsz.discordsrv.objects.managers;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure decision logic for synchronizing <b>one</b> Minecraft group with <b>one or more</b> Discord roles
 * (the roles may live in different Discord servers).
 * <p>
 * Rules:
 * <ul>
 *     <li>Roles where Minecraft is authoritative simply follow the group: they are added when the player has
 *     the group and removed when they don't.</li>
 *     <li>Roles where Discord is authoritative decide the group <b>together</b>: the player is considered
 *     to have the group if they have <b>any</b> of those roles.</li>
 * </ul>
 * With a single role this behaves exactly like the original one group &lt;-&gt; one role synchronization.
 * <p>
 * This class intentionally has no JDA/Bukkit dependencies so it can be unit tested on its own.
 */
final class GroupRoleSyncPlanner {

    private GroupRoleSyncPlanner() {}

    enum GroupAction { NONE, ADD, REMOVE }

    static final class RoleState<R> {
        final R role;
        final boolean hasRole;
        final boolean minecraftIsAuthoritative;

        RoleState(R role, boolean hasRole, boolean minecraftIsAuthoritative) {
            this.role = role;
            this.hasRole = hasRole;
            this.minecraftIsAuthoritative = minecraftIsAuthoritative;
        }
    }

    static final class Plan<R> {
        /** Roles the bot should give to the Discord member. */
        final List<R> rolesToAdd = new ArrayList<>();
        /** Roles the bot should take from the Discord member. */
        final List<R> rolesToRemove = new ArrayList<>();
        /** Roles that are already correct and the player has the group. */
        final List<R> unchangedBothTrue = new ArrayList<>();
        /** Roles that are already correct and the player doesn't have the group. */
        final List<R> unchangedBothFalse = new ArrayList<>();
        /** What to do with the Minecraft group (only ever set by roles where Discord is authoritative). */
        GroupAction groupAction = GroupAction.NONE;
        /** The roles that took part in deciding the Minecraft group (Discord authoritative). */
        final List<R> discordDecidedRoles = new ArrayList<>();
    }

    static <R> Plan<R> plan(boolean hasGroup, List<RoleState<R>> roles) {
        Plan<R> plan = new Plan<>();
        boolean discordHasAnyRole = false;

        for (RoleState<R> state : roles) {
            if (state.minecraftIsAuthoritative) {
                if (hasGroup == state.hasRole) {
                    (hasGroup ? plan.unchangedBothTrue : plan.unchangedBothFalse).add(state.role);
                } else if (!hasGroup) {
                    plan.rolesToRemove.add(state.role);
                } else {
                    plan.rolesToAdd.add(state.role);
                }
            } else {
                plan.discordDecidedRoles.add(state.role);
                if (state.hasRole) discordHasAnyRole = true;
            }
        }

        if (!plan.discordDecidedRoles.isEmpty()) {
            if (hasGroup == discordHasAnyRole) {
                (hasGroup ? plan.unchangedBothTrue : plan.unchangedBothFalse).addAll(plan.discordDecidedRoles);
            } else {
                plan.groupAction = discordHasAnyRole ? GroupAction.ADD : GroupAction.REMOVE;
            }
        }

        return plan;
    }

}
