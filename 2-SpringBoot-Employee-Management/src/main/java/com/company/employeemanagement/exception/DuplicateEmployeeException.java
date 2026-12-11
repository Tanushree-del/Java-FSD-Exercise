package com.company.employeemanagement.exception;
public class DuplicateEmployeeException extends RuntimeException {
    public DuplicateEmployeeException(String message) { super(message); }
}