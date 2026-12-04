package name.jurgenei.example.lineage.intake;

import name.jurgenei.example.lineage.LineageLoaderService;
import org.springframework.stereotype.Service;

@Service
public class CustomerIntakeService {

    private final RawCustomerRepository repository;
    private final LineageLoaderService loader;

    public CustomerIntakeService(RawCustomerRepository repository, LineageLoaderService loader) {
        this.repository = repository;
        this.loader = loader;
    }

    public void register(CustomerIntake intake) {
        String name = intake.customerName().trim();
        repository.insert(intake.customerId(), name, intake.city(), intake.annualRevenue());
        loader.runLoad();
    }
}
