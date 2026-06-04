package com.cm.employee.service;

import com.cm.dto.EmployeeDTO;
import com.cm.dto.EmployeeLoginDTO;
import com.cm.dto.EmployeePageQueryDTO;
import com.cm.entity.Employee;
import com.cm.result.PageResult;

public interface EmployeeService {

    /**
     * 员工登录
     * @param employeeLoginDTO
     * @return
     */
    Employee login(EmployeeLoginDTO employeeLoginDTO);
    void save(EmployeeDTO employeeDTO);

    PageResult pageQuery(EmployeePageQueryDTO employeePageQueryDTO);

    void startOrStop(Integer status, Long id);

    Employee getById(Long id);

    void update(EmployeeDTO employeeDTO);
}
