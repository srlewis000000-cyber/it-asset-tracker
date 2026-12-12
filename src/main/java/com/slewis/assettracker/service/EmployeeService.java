package com.slewis.assettracker.service;

import com.slewis.assettracker.dao.AssignmentDao;
import com.slewis.assettracker.dao.EmployeeDao;
import com.slewis.assettracker.model.Employee;

import java.util.List;

public class EmployeeService {
    private final EmployeeDao employees;
    private final AssignmentDao assignments;

    public EmployeeService(EmployeeDao employees, AssignmentDao assignments) {
        this.employees = employees;
        this.assignments = assignments;
    }

    public Employee add(String firstName, String lastName, String email, String department) {
        Employee employee = new Employee(firstName, lastName, email, department); // validates fields
        if (employees.findByEmail(employee.getEmail()).isPresent()) {
            throw new BusinessRuleException("An employee with email " + employee.getEmail() + " already exists.");
        }
        return employees.save(employee);
    }

    public Employee get(int id) {
        return employees.findById(id).orElseThrow(() -> new BusinessRuleException("No employee with id " + id + "."));
    }

    public List<Employee> listAll() {
        return employees.findAll();
    }

    /** Offboarding: the employee has to hand back all equipment first. */
    public void deactivate(int id) {
        Employee employee = get(id);
        if (!employee.isActive()) {
            throw new BusinessRuleException(employee.getFullName() + " is already inactive.");
        }
        int stillOut = assignments.countOpenByEmployee(id);
        if (stillOut > 0) {
            throw new BusinessRuleException(employee.getFullName() + " still has " + stillOut
                    + " asset(s) checked out. Return them first.");
        }
        employee.deactivate();
        employees.updateActive(employee);
    }
}
