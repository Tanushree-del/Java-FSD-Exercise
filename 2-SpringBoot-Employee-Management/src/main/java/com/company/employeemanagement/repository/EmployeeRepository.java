package com.company.employeemanagement.repository;

import com.company.employeemanagement.model.Employee;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface EmployeeRepository extends MongoRepository<Employee, String> {
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByMobileNumber(String mobileNumber);
    boolean existsByEmailIgnoreCaseAndEmployeeIdNot(String email, String employeeId);
    boolean existsByMobileNumberAndEmployeeIdNot(String mobileNumber, String employeeId);
    List<Employee> findByDepartment(String department);
    List<Employee> findByEmploymentType(String employmentType);
}
