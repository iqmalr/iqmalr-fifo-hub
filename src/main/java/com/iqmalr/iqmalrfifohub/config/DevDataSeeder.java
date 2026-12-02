package com.iqmalr.iqmalrfifohub.config;

import com.iqmalr.iqmalrfifohub.entity.Customer;
import com.iqmalr.iqmalrfifohub.entity.Location;
import com.iqmalr.iqmalrfifohub.entity.Product;
import com.iqmalr.iqmalrfifohub.entity.Warehouse;
import com.iqmalr.iqmalrfifohub.repository.CustomerRepository;
import com.iqmalr.iqmalrfifohub.repository.LocationRepository;
import com.iqmalr.iqmalrfifohub.repository.ProductRepository;
import com.iqmalr.iqmalrfifohub.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

// Sample data for development only. Idempotent per table. Product data is NOT verified (see DOMAIN_CATALOG.md).
@Component
@Profile("dev")
@Order(2)
@RequiredArgsConstructor
public class DevDataSeeder implements ApplicationRunner {
    private final LocationRepository locationRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;

    @Override
    public void run(ApplicationArguments args) {
        if (locationRepository.count() == 0) {
            // the default warehouse comes from migration V2
            Warehouse warehouse = warehouseRepository.findByDeletedAtIsNull().get(0);
            for (int bay = 1; bay <= 4; bay++) {
                for (int level = 1; level <= 3; level++) {
                    locationRepository.save(Location.builder()
                            .warehouse(warehouse)
                            .code("A-01-%02d-%d".formatted(bay, level))
                            .description("Rak contoh")
                            .build());
                }
            }
        }
        if (productRepository.count() == 0) {
            List<String[]> products = List.of(
                    new String[]{"DJR-SUPER-12", "Djarum Super 12 (CONTOH)", "Kretek Filter"},
                    new String[]{"DJR-SUPER-16", "Djarum Super 16 (CONTOH)", "Kretek Filter"},
                    new String[]{"DJR-WAVE-16", "Djarum Wave 16 (CONTOH)", "Kretek Mild"},
                    new String[]{"DJR-76-12", "Djarum 76 12 (CONTOH)", "Kretek"},
                    new String[]{"DJR-BLACK-12", "Djarum Black 12 (CONTOH)", "Kretek Filter"});
            products.forEach(p -> productRepository.save(Product.builder()
                    .sku(p[0]).name(p[1]).category(p[2]).slopPerCarton(20).build()));
        }
        if (customerRepository.count() == 0) {
            customerRepository.save(Customer.builder().code("TK-001").name("Toko Contoh Makmur").address("Jl. Contoh No. 1").build());
            customerRepository.save(Customer.builder().code("TK-002").name("Warung Contoh Jaya").address("Jl. Contoh No. 2").build());
        }
    }
}
