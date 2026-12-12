package com.slewis.assettracker.dao.jdbc;

import com.slewis.assettracker.dao.EmployeeDao;
import com.slewis.assettracker.db.Database;
import com.slewis.assettracker.model.Employee;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class JdbcEmployeeDao implements EmployeeDao {
    private static final String COLUMNS = "employee_id, first_name, last_name, email, department, active";

    private static final String INSERT =
            "INSERT INTO employee (first_name, last_name, email, department, active) VALUES (?, ?, ?, ?, ?)";
    private static final String UPDATE_ACTIVE = "UPDATE employee SET active = ? WHERE employee_id = ?";
    private static final String BY_ID = "SELECT " + COLUMNS + " FROM employee WHERE employee_id = ?";
    private static final String BY_EMAIL = "SELECT " + COLUMNS + " FROM employee WHERE email = ?";
    private static final String ALL = "SELECT " + COLUMNS + " FROM employee ORDER BY last_name, first_name";

    private final JdbcHelper jdbc;

    public JdbcEmployeeDao(Database database) {
        this.jdbc = new JdbcHelper(database);
    }

    @Override
    public Employee save(Employee e) {
        int id = jdbc.insert(INSERT, e.getFirstName(), e.getLastName(), e.getEmail(), e.getDepartment(), e.isActive());
        e.setId(id);
        return e;
    }

    @Override
    public void updateActive(Employee employee) {
        jdbc.update(UPDATE_ACTIVE, employee.isActive(), employee.getId());
    }

    @Override
    public Optional<Employee> findById(int id) {
        return jdbc.queryOne(BY_ID, JdbcEmployeeDao::map, id);
    }

    @Override
    public Optional<Employee> findByEmail(String email) {
        return jdbc.queryOne(BY_EMAIL, JdbcEmployeeDao::map, email.trim().toLowerCase());
    }

    @Override
    public List<Employee> findAll() {
        return jdbc.query(ALL, JdbcEmployeeDao::map);
    }

    private static Employee map(ResultSet rs) throws SQLException {
        return new Employee(
                rs.getInt("employee_id"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("email"),
                rs.getString("department"),
                rs.getInt("active") == 1);
    }
}
