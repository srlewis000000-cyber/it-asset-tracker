package com.slewis.assettracker.dao;

import com.slewis.assettracker.model.Employee;

import java.util.List;
import java.util.Optional;

public interface EmployeeDao {
    Employee save(Employee employee);

    void updateActive(Employee employee);

    Optional<Employee> findById(int id);

    Optional<Employee> findByEmail(String email);

    List<Employee> findAll();
}
