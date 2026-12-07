package com.zevra.backend.user.repository

import com.zevra.backend.user.model.AccountStatus
import com.zevra.backend.user.model.User
import com.zevra.backend.user.model.UserCreate
import com.zevra.backend.user.model.UserRole
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.DuplicateKeyException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.support.GeneratedKeyHolder
import org.springframework.jdbc.support.KeyHolder
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.sql.ResultSet
import java.sql.Statement
import java.sql.Types

@Repository
class UserRepository(private val jdbc: JdbcTemplate) {

    fun findById(id: Long): User? =
        jdbc.query(
            """
            SELECT id, email, password_hash, role, status, full_name, phone_number,
                   avatar_url, created_at, updated_at
            FROM users
            WHERE id = ?
            """.trimIndent(),
            { rs, _ -> mapUser(rs) },
            id
        ).firstOrNull()

    fun findByEmailIgnoreCase(email: String): User? =
        jdbc.query(
            """
            SELECT id, email, password_hash, role, status, full_name, phone_number,
                   avatar_url, created_at, updated_at
            FROM users
            WHERE email = ? COLLATE NOCASE
            """.trimIndent(),
            { rs, _ -> mapUser(rs) },
            email
        ).firstOrNull()

    fun existsByEmailIgnoreCase(email: String): Boolean =
        (jdbc.queryForObject(
            "SELECT COUNT(*) FROM users WHERE email = ? COLLATE NOCASE",
            Int::class.java,
            email
        ) ?: 0) > 0

    @Transactional
    fun createCustomer(create: UserCreate): User {
        val keyHolder: KeyHolder = GeneratedKeyHolder()
        try {
            jdbc.update({ connection ->
                connection.prepareStatement(
                    """
                    INSERT INTO users(email, password_hash, role, status, full_name, phone_number)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    Statement.RETURN_GENERATED_KEYS
                ).apply {
                    setString(1, create.email)
                    setString(2, create.passwordHash)
                    setString(3, create.role.name)
                    setString(4, create.status.name)
                    setString(5, create.fullName)
                    if (create.phoneNumber == null) setNull(6, Types.VARCHAR)
                    else setString(6, create.phoneNumber)
                }
            }, keyHolder)
        } catch (ex: DuplicateKeyException) {
            throw DuplicateEmailException(ex)
        } catch (ex: DataIntegrityViolationException) {
            throw DuplicateEmailException(ex)
        }

        val id = keyHolder.key?.toLong()
            ?: throw IllegalStateException("Database did not generate a user id")
        return findById(id) ?: throw IllegalStateException("Created user could not be loaded")
    }

    @Transactional
    fun createUser(create: UserCreate): User = createCustomer(create)

    fun updateProfile(id: Long, fullName: String, phoneNumber: String?, avatarUrl: String?): User? {
        jdbc.update(
            "UPDATE users SET full_name=?, phone_number=?, avatar_url=?, updated_at=strftime('%Y-%m-%dT%H:%M:%SZ','now') WHERE id=?",
            fullName, phoneNumber, avatarUrl, id
        )
        return findById(id)
    }

    fun updateStatus(id: Long, status: AccountStatus): User? {
        jdbc.update(
            "UPDATE users SET status=?, updated_at=strftime('%Y-%m-%dT%H:%M:%SZ','now') WHERE id=?",
            status.name, id
        )
        return findById(id)
    }

    fun list(role: String?, status: String?, limit: Int, offset: Int): List<User> {
        val where = mutableListOf<String>()
        val args = mutableListOf<Any>()
        if (role != null) { where += "role = ?"; args += role }
        if (status != null) { where += "status = ?"; args += status }
        val clause = if (where.isEmpty()) "" else "WHERE " + where.joinToString(" AND ")
        args += limit; args += offset
        return jdbc.query(
            "SELECT id,email,password_hash,role,status,full_name,phone_number,avatar_url,created_at,updated_at FROM users $clause ORDER BY id LIMIT ? OFFSET ?",
            { rs, _ -> mapUser(rs) }, *args.toTypedArray()
        )
    }

    fun count(role: String?, status: String?): Long {
        val where = mutableListOf<String>()
        val args = mutableListOf<Any>()
        if (role != null) { where += "role = ?"; args += role }
        if (status != null) { where += "status = ?"; args += status }
        val clause = if (where.isEmpty()) "" else "WHERE " + where.joinToString(" AND ")
        return jdbc.queryForObject("SELECT COUNT(*) FROM users $clause", Long::class.java, *args.toTypedArray()) ?: 0
    }

    fun existsAdmin(): Boolean =
        (jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE role='ADMIN'", Int::class.java) ?: 0) > 0

    private fun mapUser(rs: ResultSet) = User(
        id = rs.getLong("id"),
        email = rs.getString("email"),
        passwordHash = rs.getString("password_hash"),
        role = UserRole.valueOf(rs.getString("role")),
        status = AccountStatus.valueOf(rs.getString("status")),
        fullName = rs.getString("full_name"),
        phoneNumber = rs.getString("phone_number"),
        avatarUrl = rs.getString("avatar_url"),
        createdAt = rs.getString("created_at"),
        updatedAt = rs.getString("updated_at")
    )

    class DuplicateEmailException(cause: Throwable) :
        RuntimeException("Email already exists", cause)
}
