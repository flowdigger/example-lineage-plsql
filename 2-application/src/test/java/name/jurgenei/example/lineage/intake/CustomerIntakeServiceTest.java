package name.jurgenei.example.lineage.intake;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import name.jurgenei.example.lineage.LineageLoaderRepository;
import name.jurgenei.example.lineage.LineageLoaderService;
import org.junit.jupiter.api.Test;

class CustomerIntakeServiceTest {

    @Test
    void trimsNameStoresRawCustomerAndTriggersLoad() {
        List<List<Object>> inserted = new ArrayList<>();
        int[] loads = {0};
        RawCustomerRepository repository = (id, name, city, revenue) -> inserted.add(List.of(id, name, city, revenue));
        LineageLoaderService loader = new LineageLoaderService(new LineageLoaderRepository(null) {
            @Override
            public void loadCustomerLineage() {
                loads[0]++;
            }
        });

        new CustomerIntakeService(repository, loader)
                .register(new CustomerIntake("C1", "  Ada  ", "Amsterdam", BigDecimal.TEN));

        assertEquals(List.of(List.of("C1", "Ada", "Amsterdam", BigDecimal.TEN)), inserted);
        assertEquals(1, loads[0]);
    }
}
