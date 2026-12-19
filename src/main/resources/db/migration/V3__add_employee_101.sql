INSERT INTO employees (id, first_name, last_name, email, annual_leave_allowance)
    OVERRIDING SYSTEM VALUE
VALUES (101, 'Grace', 'Achieng', 'grace.achieng@example.com', 20);

-- keep the id generator in sync so the next generated id is 102, not a collision
SELECT setval(
               pg_get_serial_sequence('employees', 'id'),
               (SELECT MAX(id) FROM employees)
       );