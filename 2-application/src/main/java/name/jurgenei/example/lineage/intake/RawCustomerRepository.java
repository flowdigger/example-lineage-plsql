package name.jurgenei.example.lineage.intake;

import java.math.BigDecimal;

public interface RawCustomerRepository {

    void insert(String customerId, String customerName, String city, BigDecimal annualRevenue);
}
