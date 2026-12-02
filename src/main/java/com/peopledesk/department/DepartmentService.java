package com.peopledesk.department;

import com.peopledesk.audit.AuditService;
import com.peopledesk.common.BusinessException;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.employee.EmploymentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DepartmentService {

    private final DepartmentRepository departments;
    private final EmployeeRepository employees;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<DepartmentRow> rows() {
        return departments.findAllByOrderByNameAsc().stream()
                .map(d -> new DepartmentRow(d, employees.countByDepartmentIdAndStatus(d.getId(), EmploymentStatus.ACTIVE)))
                .toList();
    }

    @Transactional
    public void create(String name) {
        String clean = clean(name);
        if (departments.existsByNameIgnoreCase(clean)) throw new BusinessException("A department with that name already exists.");
        Department d = new Department();
        d.setName(clean);
        departments.save(d);
        audit.log("DEPARTMENT_CREATED", "Department", d.getId(), clean);
    }

    @Transactional
    public void rename(Long id, String name) {
        Department d = get(id);
        String clean = clean(name);
        if (departments.existsByNameIgnoreCaseAndIdNot(clean, id)) throw new BusinessException("A department with that name already exists.");
        String old = d.getName();
        d.setName(clean);
        audit.log("DEPARTMENT_RENAMED", "Department", id, old + " to " + clean);
    }

    /** A department that still has active employees cannot be deactivated. */
    @Transactional
    public void setActive(Long id, boolean active) {
        Department d = get(id);
        if (!active && employees.countByDepartmentIdAndStatus(id, EmploymentStatus.ACTIVE) > 0) {
            throw new BusinessException("This department still has active employees. Move them to another department first.");
        }
        d.setActive(active);
        audit.log(active ? "DEPARTMENT_ACTIVATED" : "DEPARTMENT_DEACTIVATED", "Department", id, d.getName());
    }

    private Department get(Long id) {
        return departments.findById(id).orElseThrow(() -> new BusinessException("Department not found."));
    }

    private String clean(String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty() || n.length() > 100) throw new BusinessException("Enter a department name of up to 100 characters.");
        return n;
    }
}
