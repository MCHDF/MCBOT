package me.mchdf.mcbot.dashboard;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;

/** 소유자가 대시보드 접근을 허락한 역할과 유저. 소유자 자신은 들어 있지 않습니다. */
public record AccessGrants(Set<Long> roleIds, Set<Long> userIds) {

    public static final AccessGrants NONE = new AccessGrants(Set.of(), Set.of());

    public AccessGrants {
        roleIds = Set.copyOf(roleIds);
        userIds = Set.copyOf(userIds);
    }

    public boolean isEmpty() {
        return roleIds.isEmpty() && userIds.isEmpty();
    }

    /** @param memberRoleIds 이 유저가 지금 서버에서 가진 역할 */
    public boolean allows(long userId, Collection<Long> memberRoleIds) {
        return userIds.contains(userId) || !Collections.disjoint(roleIds, memberRoleIds);
    }
}
