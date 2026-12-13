package com.agriva.identity.port;

import com.agriva.shared.models.ref.UserRef;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

public interface FinanceUserLookupPort {

    Map<UUID, UserRef> findUsers(Collection<UUID> userIds);
}