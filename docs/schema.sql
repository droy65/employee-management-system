-- Reference MySQL 8 schema for PeopleDesk Employee Management System.
-- Hibernate (ddl-auto=update) manages these tables automatically at startup,
-- or you may run this script manually for schema inspection.

CREATE DATABASE IF NOT EXISTS ems_db;
USE ems_db;

CREATE TABLE IF NOT EXISTS employees (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_code VARCHAR(24) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    department VARCHAR(80) NOT NULL,
    designation VARCHAR(100) NOT NULL,
    joining_date DATE NOT NULL,
    phone VARCHAR(30) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    employment_type VARCHAR(24) NOT NULL DEFAULT 'FULL_TIME',
    location VARCHAR(100) DEFAULT 'Headquarters',
    manager_name VARCHAR(120),
    salary DECIMAL(12, 2),
    annual_leave_balance INT NOT NULL DEFAULT 18,
    sick_leave_balance INT NOT NULL DEFAULT 10,
    casual_leave_balance INT NOT NULL DEFAULT 8,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(150) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    employee_id BIGINT UNIQUE,
    active BIT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL,
    CONSTRAINT fk_users_employee FOREIGN KEY (employee_id) REFERENCES employees(id)
);

CREATE TABLE IF NOT EXISTS attendance (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    attendance_date DATE NOT NULL,
    status VARCHAR(24) NOT NULL,
    work_mode VARCHAR(20) NOT NULL,
    check_in_time TIME,
    check_out_time TIME,
    notes VARCHAR(255),
    CONSTRAINT uk_attendance_emp_date UNIQUE (employee_id, attendance_date),
    CONSTRAINT fk_attendance_employee FOREIGN KEY (employee_id) REFERENCES employees(id)
);

CREATE TABLE IF NOT EXISTS leave_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    leave_type VARCHAR(24) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    days_count INT NOT NULL,
    reason VARCHAR(600) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    reviewer_comment VARCHAR(400),
    reviewed_by VARCHAR(150),
    reviewed_at DATETIME,
    created_at DATETIME NOT NULL,
    CONSTRAINT fk_leave_employee FOREIGN KEY (employee_id) REFERENCES employees(id)
);

CREATE TABLE IF NOT EXISTS announcements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(140) NOT NULL,
    content VARCHAR(1000) NOT NULL,
    category VARCHAR(24) NOT NULL,
    event_date DATE,
    pinned BIT NOT NULL DEFAULT 0,
    created_by VARCHAR(150) NOT NULL,
    created_at DATETIME NOT NULL
);
