package com.lifeadmin;

import com.lifeadmin.dao.Database;
import com.lifeadmin.dao.UserDao;
import com.lifeadmin.model.Role;
import com.lifeadmin.model.User;

/** Creates accounts directly in the database for tests (skips slow password hashing). */
final class TestUsers {

    private TestUsers() {
    }

    static User student(Database db, String email, String roll) {
        return new UserDao(db).insert(new User(email, roll, null, "test-hash", Role.STUDENT, true));
    }

    static User authority(Database db, String email) {
        return new UserDao(db).insert(new User(email, null, "Guard", "test-hash", Role.AUTHORITY, true));
    }
}
