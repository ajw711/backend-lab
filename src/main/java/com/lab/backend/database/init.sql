use backend_lab;
create table member (
                        id bigint not null auto_increment,
                        name varchar(100) not null,
                        age int not null,
                        status varchar(20) not null,
                        created_at dateTime not null,
                        primary key(id)
);

create table orders (
                        id bigint not null auto_increment,
                        member_id bigint not null,
                        status varchar(20) not null,
                        amount bigint not null,
                        created_at dateTime not null,
                        primary key(id),
                        constraint fk_orders_member
                            foreign key(member_id)
                                references member(id)
)

CREATE TABLE numbers (
                         n INT NOT NULL PRIMARY KEY
);

INSERT INTO numbers (n)
SELECT ones.n
           + tens.n * 10
           + hundreds.n * 100
FROM
    (
        SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
        UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9
    ) ones
        CROSS JOIN
    (
        SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
        UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9
    ) tens
        CROSS JOIN
    (
        SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
        UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9
    ) hundreds;

select count(*), min(n), max(n) from numbers;


INSERT INTO member (
    name,
    age,
    status,
    created_at
)
SELECT
    CONCAT('member-', (a.n * 1000 + b.n) + 1),

    20 + MOD(a.n * 1000 + b.n, 41),

    CASE
        WHEN MOD(a.n * 1000 + b.n, 10) < 7 THEN 'ACTIVE'
        WHEN MOD(a.n * 1000 + b.n, 10) < 9 THEN 'INACTIVE'
        ELSE 'BLOCKED'
        END,

    DATE_ADD(
            '2023-01-01 00:00:00',
            INTERVAL MOD(a.n * 1000 + b.n, 1200) DAY
    )

FROM numbers a
         CROSS JOIN numbers b
WHERE (a.n * 1000 + b.n) < 300000;

INSERT INTO orders (
    member_id,
    status,
    amount,
    created_at
)
SELECT
    MOD(a.n * 1000 + b.n, 300000) + 1,

    CASE
        WHEN MOD(a.n * 1000 + b.n, 20) < 12 THEN 'DONE'
        WHEN MOD(a.n * 1000 + b.n, 20) < 17 THEN 'PENDING'
        ELSE 'CANCEL'
        END,

    1000 + MOD(a.n * 1000 + b.n, 500000),

    DATE_ADD(
            '2023-01-01 00:00:00',
            INTERVAL MOD(a.n * 1000 + b.n, 1200) DAY
    )

FROM numbers a
         CROSS JOIN numbers b;

select count(*) from member;
select count(*) from orders;

SELECT *
FROM member
WHERE status = 'BLOCKED';


CREATE TABLE join_parent (
                             id BIGINT NOT NULL AUTO_INCREMENT,
                             name VARCHAR(50) NOT NULL,
                             PRIMARY KEY (id)
);

CREATE TABLE join_child (
                            id BIGINT NOT NULL AUTO_INCREMENT,
                            parent_id BIGINT NOT NULL,
                            value VARCHAR(50) NOT NULL,
                            PRIMARY KEY (id)
);

INSERT INTO join_parent(name)
SELECT CONCAT('parent-', n)
FROM numbers
WHERE n < 1000;

INSERT INTO join_child(parent_id, value)
SELECT
    MOD(a.n * 1000 + b.n, 1000) + 1,
    CONCAT('child-', a.n * 1000 + b.n)
FROM numbers a
         CROSS JOIN numbers b
WHERE a.n * 1000 + b.n < 100000;


INSERT INTO join_child(parent_id, value)
SELECT
    (SELECT id
     FROM join_parent
     WHERE name = 'parent-123'),
    CONCAT('skew-child-', a.n * 1000 + b.n)
FROM numbers a
         CROSS JOIN numbers b
WHERE a.n * 1000 + b.n < 50000;

