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

import github.scarsz.discordsrv.objects.managers.GroupRoleSyncPlanner.GroupAction;
import github.scarsz.discordsrv.objects.managers.GroupRoleSyncPlanner.Plan;
import github.scarsz.discordsrv.objects.managers.GroupRoleSyncPlanner.RoleState;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class GroupRoleSyncPlannerTest {

    private static RoleState<String> role(String id, boolean hasRole, boolean minecraftIsAuthoritative) {
        return new RoleState<>(id, hasRole, minecraftIsAuthoritative);
    }

    @Test
    public void singleRoleMinecraftAuthoritativeFollowsGroup() {
        Plan<String> add = GroupRoleSyncPlanner.plan(true, Arrays.asList(role("A", false, true)));
        assertEquals(Arrays.asList("A"), add.rolesToAdd);
        assertEquals(GroupAction.NONE, add.groupAction);

        Plan<String> remove = GroupRoleSyncPlanner.plan(false, Arrays.asList(role("A", true, true)));
        assertEquals(Arrays.asList("A"), remove.rolesToRemove);

        Plan<String> same = GroupRoleSyncPlanner.plan(true, Arrays.asList(role("A", true, true)));
        assertTrue(same.rolesToAdd.isEmpty() && same.rolesToRemove.isEmpty());
        assertEquals(Arrays.asList("A"), same.unchangedBothTrue);
    }

    @Test
    public void singleRoleDiscordAuthoritativeChangesGroup() {
        assertEquals(GroupAction.ADD, GroupRoleSyncPlanner.plan(false, Arrays.asList(role("A", true, false))).groupAction);
        assertEquals(GroupAction.REMOVE, GroupRoleSyncPlanner.plan(true, Arrays.asList(role("A", false, false))).groupAction);
        assertEquals(GroupAction.NONE, GroupRoleSyncPlanner.plan(false, Arrays.asList(role("A", false, false))).groupAction);
    }

    @Test
    public void multipleRolesMinecraftAuthoritativeEveryRoleFollowsGroup() {
        Plan<String> add = GroupRoleSyncPlanner.plan(true, Arrays.asList(role("A", false, true), role("B", false, true)));
        assertEquals(Arrays.asList("A", "B"), add.rolesToAdd);

        Plan<String> remove = GroupRoleSyncPlanner.plan(false, Arrays.asList(role("A", true, true), role("B", true, true)));
        assertEquals(Arrays.asList("A", "B"), remove.rolesToRemove);

        Plan<String> partial = GroupRoleSyncPlanner.plan(true, Arrays.asList(role("A", true, true), role("B", false, true)));
        assertEquals(Arrays.asList("B"), partial.rolesToAdd);
        assertEquals(Arrays.asList("A"), partial.unchangedBothTrue);
    }

    @Test
    public void multipleRolesDiscordAuthoritativeUsesAnyRule() {
        // having just one of the roles is enough to keep the group
        assertEquals(GroupAction.NONE, GroupRoleSyncPlanner.plan(true, Arrays.asList(role("A", true, false), role("B", false, false))).groupAction);
        // losing the role in one server but keeping it in the other keeps the group
        assertEquals(GroupAction.NONE, GroupRoleSyncPlanner.plan(true, Arrays.asList(role("A", false, false), role("B", true, false))).groupAction);
        // any role grants the group
        assertEquals(GroupAction.ADD, GroupRoleSyncPlanner.plan(false, Arrays.asList(role("A", false, false), role("B", true, false))).groupAction);
        // no roles at all takes the group away
        assertEquals(GroupAction.REMOVE, GroupRoleSyncPlanner.plan(true, Arrays.asList(role("A", false, false), role("B", false, false))).groupAction);
        assertEquals(GroupAction.NONE, GroupRoleSyncPlanner.plan(false, Arrays.asList(role("A", false, false), role("B", false, false))).groupAction);
    }

    @Test
    public void mixedAuthority() {
        // a managed role (Discord decides) next to a normal role (Minecraft decides)
        Plan<String> plan = GroupRoleSyncPlanner.plan(false, Arrays.asList(role("managed", true, false), role("normal", true, true)));
        assertEquals(Arrays.asList("normal"), plan.rolesToRemove);
        assertEquals(GroupAction.ADD, plan.groupAction);
    }

    @Test
    public void noUsableRolesDoesNothing() {
        Plan<String> plan = GroupRoleSyncPlanner.plan(true, Collections.<RoleState<String>>emptyList());
        assertEquals(GroupAction.NONE, plan.groupAction);
        assertTrue(plan.rolesToAdd.isEmpty() && plan.rolesToRemove.isEmpty());
    }

}
