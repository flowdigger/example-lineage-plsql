package name.jurgenei.example.lineage.intake;

import java.math.BigDecimal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcRawCustomerRepository implements RawCustomerRepository {

    private static final String INSERT_SQL = """
            insert into raw_customer (customer_id, customer_name, city, annual_revenue)
            values (?, ?, ?, ?)""";

    private final JdbcTemplate jdbcTemplate;

    public JdbcRawCustomerRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(String customerId, String customerName, String city, BigDecimal annualRevenue) {
        jdbcTemplate.update(INSERT_SQL, customerId, customerName, city, annualRevenue);
    }
}
