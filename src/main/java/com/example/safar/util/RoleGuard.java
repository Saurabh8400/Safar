package com.example.safar.util;

import com.example.safar.enums.Role;
import com.example.safar.exception.ForbiddenException;
import com.example.safar.model.UserAccount;

public final class RoleGuard {

    private RoleGuard() {
    }

    public static void require(UserAccount account, Role role) {
        if (account.getRole() != role) {
            throw new ForbiddenException("This action is only available to "
                    + role.name().toLowerCase() + "s");
        }
    }
}
