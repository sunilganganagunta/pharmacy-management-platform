package com.medicore.config;

import com.medicore.entity.*;
import com.medicore.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final MedicineCategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final MedicineRepository medicineRepository;
    private final CustomerRepository customerRepository;
    private final SaleRepository saleRepository;
    private final NotificationRepository notificationRepository;

    @Value("${medicore.admin.default-password:Admin@123}")
    private String adminPassword;

    @Value("${medicore.pharmacist.default-password:Pharmacist@123}")
    private String pharmacistPassword;

    @Value("${medicore.cashier.default-password:Cashier@123}")
    private String cashierPassword;

    @Value("${medicore.inventory-manager.default-password:Inventory@123}")
    private String inventoryManagerPassword;

    public DataInitializer(UserRepository userRepository,
                           PasswordEncoder passwordEncoder,
                           MedicineCategoryRepository categoryRepository,
                           SupplierRepository supplierRepository,
                           MedicineRepository medicineRepository,
                           CustomerRepository customerRepository,
                           SaleRepository saleRepository,
                           NotificationRepository notificationRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
        this.medicineRepository = medicineRepository;
        this.customerRepository = customerRepository;
        this.saleRepository = saleRepository;
        this.notificationRepository = notificationRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        initializeUsers();
        initializeClinicalDataIfEmpty();
    }

    private void initializeUsers() {
        boolean initializedAny = false;

        // 1. Ensure default admin user exists
        if (!userRepository.existsByUsername("admin")) {
            User admin = new User(
                    "admin",
                    "admin@medicore.com",
                    passwordEncoder.encode(adminPassword),
                    "Dr. Sunil Sharma (Admin)",
                    "+91 98765 43210",
                    User.Role.ADMIN
            );
            userRepository.save(admin);
            logger.info("Initialized default ADMIN user: admin@medicore.com");
            initializedAny = true;
        }

        // 2. Ensure default pharmacist user exists and credentials match configured default
        userRepository.findByUsername("pharmacist").ifPresentOrElse(
                pharmacist -> {
                    if (!passwordEncoder.matches(pharmacistPassword, pharmacist.getPasswordHash())) {
                        if (passwordEncoder.matches("Admin@123", pharmacist.getPasswordHash())) {
                            pharmacist.setPasswordHash(passwordEncoder.encode(pharmacistPassword));
                            userRepository.save(pharmacist);
                            logger.info("Synchronized existing default PHARMACIST user password to configured default");
                        }
                    }
                },
                () -> {
                    User pharmacist = new User(
                            "pharmacist",
                            "pharmacist@medicore.com",
                            passwordEncoder.encode(pharmacistPassword),
                            "Priya Patel (Lead Pharmacist)",
                            "+91 98765 43211",
                            User.Role.PHARMACIST
                    );
                    userRepository.save(pharmacist);
                    logger.info("Initialized default PHARMACIST user: pharmacist@medicore.com");
                }
        );

        // 3. Ensure default cashier user exists (SEC-03 3-tier RBAC)
        if (!userRepository.existsByUsername("cashier")) {
            User cashier = new User(
                    "cashier",
                    "cashier@medicore.com",
                    passwordEncoder.encode(cashierPassword),
                    "Rahul Verma (Lead Cashier)",
                    "+91 98765 43212",
                    User.Role.CASHIER
            );
            userRepository.save(cashier);
            logger.info("Initialized default CASHIER user: cashier@medicore.com");
            initializedAny = true;
        }

        // 4. Ensure default inventory manager user exists (SEC-03 4-tier RBAC)
        if (!userRepository.existsByUsername("inventory")) {
            User inventoryMgr = new User(
                    "inventory",
                    "inventory@medicore.com",
                    passwordEncoder.encode(inventoryManagerPassword),
                    "Karan Patel (Inventory Manager)",
                    "+91 98765 43213",
                    User.Role.INVENTORY_MANAGER
            );
            userRepository.save(inventoryMgr);
            logger.info("Initialized default INVENTORY_MANAGER user: inventory@medicore.com");
            initializedAny = true;
        }

        if (initializedAny) {
            logger.warn("SECURITY NOTICE: Default seeded user accounts are active. Ensure all passwords are rotated prior to ingesting live clinical data.");
        }
    }

    private void initializeClinicalDataIfEmpty() {
        if (categoryRepository.count() > 0 && medicineRepository.count() > 0) {
            return; // Data already exists (e.g. from PostgreSQL Flyway seed)
        }

        logger.info("Initializing clinical pharmacy seed data for local development...");

        // 1. Categories
        MedicineCategory antibiotics = categoryRepository.save(new MedicineCategory("Antibiotics", "Broad and narrow spectrum antibacterial medicines"));
        MedicineCategory analgesics = categoryRepository.save(new MedicineCategory("Analgesics & Pain Relief", "Pain relievers, antipyretics, and anti-inflammatory drugs"));
        MedicineCategory cardiovascular = categoryRepository.save(new MedicineCategory("Cardiovascular", "Blood pressure, cardiac, and circulatory medications"));
        MedicineCategory gastro = categoryRepository.save(new MedicineCategory("Gastrointestinal", "Antacids, PPIs, anti-diarrheal, and digestive aids"));
        MedicineCategory respiratory = categoryRepository.save(new MedicineCategory("Respiratory", "Bronchodilators, antihistamines, and cough syrups"));
        MedicineCategory dermatology = categoryRepository.save(new MedicineCategory("Dermatology", "Topical creams, ointments, and anti-fungal treatments"));
        MedicineCategory vitamins = categoryRepository.save(new MedicineCategory("Vitamins & Supplements", "Multivitamins, minerals, and dietary supplements"));
        MedicineCategory diabetes = categoryRepository.save(new MedicineCategory("Diabetes Care", "Insulin, oral hypoglycemics, and test strips"));

        // 2. Suppliers
        Supplier sunPharma = supplierRepository.save(new Supplier("Sun Pharma Dist", "Sun Pharmaceutical Industries Ltd", "Rajesh Gupta", "orders@sunpharma-dist.com", "+91 22 6645 5656", "Plot 201, MIDC Industrial Area, Mumbai, MH"));
        Supplier cipla = supplierRepository.save(new Supplier("Cipla Healthcare Care", "Cipla Ltd Distribution Network", "Ananya Verma", "supply@ciplacare.com", "+91 22 2482 6000", "Cipla House, Peninsula Business Park, Mumbai, MH"));
        Supplier drReddy = supplierRepository.save(new Supplier("Dr. Reddy Direct", "Dr. Reddy Laboratories Logistics", "Vikram Malhotra", "logistics@drreddys.com", "+91 40 4900 2900", "Road No. 3, Banjara Hills, Hyderabad, TS"));
        Supplier abbott = supplierRepository.save(new Supplier("Abbott India Supply", "Abbott India Healthcare Solutions", "Sneha Kulkarni", "orders@abbott-dist.com", "+91 22 3816 2000", "Godrej BKC, Bandra Kurla Complex, Mumbai, MH"));
        Supplier torrent = supplierRepository.save(new Supplier("Torrent Pharma Logistics", "Torrent Pharmaceuticals Ltd", "Amit Joshi", "dispatch@torrentpharma.com", "+91 79 2659 9000", "Torrent House, Off Ashram Road, Ahmedabad, GJ"));

        // 3. Customers
        Customer c1 = customerRepository.save(new Customer("Rahul Sharma", "+91 98765 11111", "rahul.sharma@gmail.com", "Flat 402, Green Valley Apartments, Mumbai"));
        Customer c2 = customerRepository.save(new Customer("Anita Desai", "+91 98765 22222", "anita.desai@yahoo.com", "Plot 12, Sector 15, Vashi, Navi Mumbai"));
        Customer c3 = customerRepository.save(new Customer("Ramesh Patel", "+91 98765 33333", "ramesh.patel@outlook.com", "304 Navrang Tower, Andheri East, Mumbai"));
        Customer c4 = customerRepository.save(new Customer("Sunita Verma", "+91 98765 44444", "sunita.v@gmail.com", "B-103 Sunrise Co-op, Thane West, MH"));
        Customer c5 = customerRepository.save(new Customer("Amit Kumar", "+91 98765 55555", "amit.k@rediffmail.com", "Row House 7, Palm Beach Road, Sanpada"));

        // 4. Medicines
        LocalDate now = LocalDate.now();

        Medicine m1 = createMed("Augmentin 625 Duo", "Amoxicillin + Clavulanic Acid", "GlaxoSmithKline", antibiotics, "GSK Healthcare", "AUG-2026-01", "890103001001", 145.00, 204.50, 85, 20, now.minusDays(120), now.plusDays(500), sunPharma, "Broad-spectrum antibiotic tablet for bacterial infections");
        Medicine m2 = createMed("Azithral 500mg", "Azithromycin", "Alembic Pharmaceuticals", antibiotics, "Alembic Pharma", "AZI-2026-92", "890103001002", 88.00, 132.00, 45, 15, now.minusDays(90), now.plusDays(420), cipla, "Macrolide antibiotic for respiratory tract infections");
        Medicine m3 = createMed("Dolo 650mg", "Paracetamol", "Micro Labs Ltd", analgesics, "Micro Labs", "DOL-2026-44", "890103001003", 18.50, 34.00, 320, 50, now.minusDays(60), now.plusDays(700), drReddy, "Fast-acting fever and mild to moderate pain reliever");
        Medicine m4 = createMed("Combiflam Tablet", "Ibuprofen + Paracetamol", "Sanofi India", analgesics, "Sanofi India Ltd", "CMB-2026-15", "890103001004", 22.00, 42.50, 160, 30, now.minusDays(100), now.plusDays(550), abbott, "Anti-inflammatory analgesic for body ache and fever");
        Medicine m5 = createMed("Telma 40mg", "Telmisartan", "Glenmark Pharmaceuticals", cardiovascular, "Glenmark", "TLM-2026-88", "890103001005", 92.00, 148.00, 75, 25, now.minusDays(150), now.plusDays(600), sunPharma, "Angiotensin receptor blocker for hypertension");
        Medicine m6 = createMed("Pan-D Capsule", "Pantoprazole + Domperidone", "Alkem Laboratories", gastro, "Alkem Labs", "PND-2026-33", "890103001006", 110.00, 175.00, 110, 25, now.minusDays(80), now.plusDays(480), cipla, "Proton pump inhibitor with prokinetic for GERD and acidity");
        Medicine m7 = createMed("Montair-LC", "Montelukast + Levocetirizine", "Cipla Ltd", respiratory, "Cipla Ltd", "MLC-2026-72", "890103001007", 135.00, 215.00, 95, 20, now.minusDays(40), now.plusDays(650), cipla, "Anti-allergic combination for asthma and allergic rhinitis");
        Medicine m8 = createMed("Becosules Z", "B-Complex + Vitamin C + Zinc", "Pfizer India", vitamins, "Pfizer India", "BCS-2026-11", "890103001008", 35.00, 56.00, 220, 40, now.minusDays(70), now.plusDays(720), abbott, "Daily multivitamin capsule for energy and immunity");
        Medicine m9 = createMed("Glycomet GP 1", "Metformin + Glimepiride", "USV Private Ltd", diabetes, "USV Ltd", "GLY-2026-55", "890103001009", 70.00, 115.00, 80, 20, now.minusDays(95), now.plusDays(400), drReddy, "Oral anti-diabetic medication for Type 2 diabetes");

        // Low stock alerts
        Medicine m10 = createMed("Ciproglen 500mg", "Ciprofloxacin", "Glenmark", antibiotics, "Glenmark", "CIP-2026-03", "890103001010", 42.00, 72.00, 5, 25, now.minusDays(140), now.plusDays(300), torrent, "Fluoroquinolone antibiotic for urinary and gastrointestinal infections");
        Medicine m11 = createMed("Amlong 5mg", "Amlodipine", "Micro Labs", cardiovascular, "Micro Labs", "AML-2026-19", "890103001011", 28.00, 49.00, 8, 30, now.minusDays(110), now.plusDays(450), drReddy, "Calcium channel blocker for blood pressure regulation");
        Medicine m12 = createMed("Ascoril LS Syrup", "Levosalbutamol + Ambroxol", "Glenmark", respiratory, "Glenmark", "ASC-2026-08", "890103001012", 68.00, 118.00, 4, 15, now.minusDays(50), now.plusDays(240), torrent, "Expectorant cough syrup for productive cough");

        // Expiring soon (<30 days)
        Medicine m13 = createMed("Cefix 200mg", "Cefixime", "Cipla Ltd", antibiotics, "Cipla Ltd", "CFX-2025-99", "890103001013", 95.00, 150.00, 18, 15, now.minusDays(340), now.plusDays(14), cipla, "Third generation cephalosporin antibiotic");
        Medicine m14 = createMed("Allegra 120mg", "Fexofenadine", "Sanofi India", respiratory, "Sanofi", "ALG-2025-41", "890103001014", 125.00, 198.00, 22, 10, now.minusDays(330), now.plusDays(22), abbott, "Non-drowsy antihistamine for seasonal allergy relief");

        // Expired
        Medicine m15 = createMed("Amoxil 250mg Suspension", "Amoxicillin", "GSK", antibiotics, "GSK", "AMX-2024-12", "890103001015", 55.00, 89.00, 12, 10, now.minusDays(400), now.minusDays(15), sunPharma, "Pediatric oral antibiotic suspension");

        medicineRepository.saveAll(List.of(m1, m2, m3, m4, m5, m6, m7, m8, m9, m10, m11, m12, m13, m14, m15));

        // 5. Completed Sales Transactions (Populate real revenue, charts, and customer purchase history)
        User pharmacistUser = userRepository.findByUsername("pharmacist").orElse(null);

        createSampleSale("INV-10001", c1, pharmacistUser, Instant.now().minus(6, ChronoUnit.DAYS), Sale.PaymentMethod.UPI, m3, 10, m4, 4);
        createSampleSale("INV-10002", c2, pharmacistUser, Instant.now().minus(5, ChronoUnit.DAYS), Sale.PaymentMethod.CARD, m5, 2, m6, 2);
        createSampleSale("INV-10003", c3, pharmacistUser, Instant.now().minus(4, ChronoUnit.DAYS), Sale.PaymentMethod.CASH, m7, 3, m8, 5);
        createSampleSale("INV-10004", c4, pharmacistUser, Instant.now().minus(3, ChronoUnit.DAYS), Sale.PaymentMethod.UPI, m1, 2, m3, 5);
        createSampleSale("INV-10005", c5, pharmacistUser, Instant.now().minus(2, ChronoUnit.DAYS), Sale.PaymentMethod.CASH, m9, 4, m8, 2);
        createSampleSale("INV-10006", c1, pharmacistUser, Instant.now().minus(1, ChronoUnit.DAYS), Sale.PaymentMethod.CARD, m2, 3, m4, 3);
        createSampleSale("INV-10007", null, pharmacistUser, Instant.now().minus(2, ChronoUnit.HOURS), Sale.PaymentMethod.CASH, m3, 4, m6, 1);
        createSampleSale("INV-10008", c2, pharmacistUser, Instant.now().minus(30, ChronoUnit.MINUTES), Sale.PaymentMethod.UPI, m1, 1, m7, 2);

        // 6. Notifications
        notificationRepository.save(new Notification("Low Stock Alert: Ciproglen 500mg", "Stock level reached 5 (Minimum threshold: 25)", Notification.Type.LOW_STOCK, "MED-" + m10.getId()));
        notificationRepository.save(new Notification("Low Stock Alert: Amlong 5mg", "Stock level reached 8 (Minimum threshold: 30)", Notification.Type.LOW_STOCK, "MED-" + m11.getId()));
        notificationRepository.save(new Notification("Low Stock Alert: Ascoril LS Syrup", "Stock level reached 4 (Minimum threshold: 15)", Notification.Type.LOW_STOCK, "MED-" + m12.getId()));
        notificationRepository.save(new Notification("Expiry Alert: Cefix 200mg", "Batch CFX-2025-99 expires in 14 days", Notification.Type.EXPIRY_WARNING, "MED-" + m13.getId()));
        notificationRepository.save(new Notification("Expiry Alert: Allegra 120mg", "Batch ALG-2025-41 expires in 22 days", Notification.Type.EXPIRY_WARNING, "MED-" + m14.getId()));
        notificationRepository.save(new Notification("Critical Expiry: Amoxil 250mg", "Batch AMX-2024-12 expired 15 days ago. Quarantined.", Notification.Type.EXPIRED, "MED-" + m15.getId()));

        logger.info("Clinical pharmacy seed data successfully initialized (15 medicines, 8 categories, 5 suppliers, 5 customers, 8 sales transactions).");
    }

    private Medicine createMed(String name, String generic, String brand, MedicineCategory cat, String mfr, String batch, String barcode, double buyPrice, double sellPrice, int qty, int minStock, LocalDate mfgDate, LocalDate expDate, Supplier supp, String desc) {
        Medicine m = new Medicine();
        m.setName(name);
        m.setGenericName(generic);
        m.setBrand(brand);
        m.setCategory(cat);
        m.setManufacturer(mfr);
        m.setBatchNumber(batch);
        m.setBarcode(barcode);
        m.setPurchasePrice(BigDecimal.valueOf(buyPrice));
        m.setSellingPrice(BigDecimal.valueOf(sellPrice));
        m.setAvailableQuantity(qty);
        m.setMinimumStock(minStock);
        m.setManufacturingDate(mfgDate);
        m.setExpiryDate(expDate);
        m.setSupplier(supp);
        m.setDescription(desc);
        m.setActive(true);
        return m;
    }

    private void createSampleSale(String invNumber, Customer customer, User pharmacist, Instant saleDate, Sale.PaymentMethod paymentMethod, Medicine m1, int q1, Medicine m2, int q2) {
        Sale sale = new Sale();
        sale.setInvoiceNumber(invNumber);
        sale.setCustomer(customer);
        sale.setCustomerName(customer != null ? customer.getName() : "Walk-in Customer");
        sale.setSaleDate(saleDate);
        sale.setPharmacist(pharmacist);
        sale.setPaymentMethod(paymentMethod);
        sale.setStatus(Sale.Status.COMPLETED);

        BigDecimal sub1 = m1.getSellingPrice().multiply(BigDecimal.valueOf(q1));
        BigDecimal sub2 = m2.getSellingPrice().multiply(BigDecimal.valueOf(q2));
        BigDecimal subtotal = sub1.add(sub2);

        BigDecimal taxPercent = BigDecimal.valueOf(5.00); // 5% GST
        BigDecimal taxAmount = subtotal.multiply(taxPercent).divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(taxAmount);

        sale.setSubtotal(subtotal);
        sale.setTaxPercent(taxPercent);
        sale.setTaxAmount(taxAmount);
        sale.setDiscountPercent(BigDecimal.ZERO);
        sale.setDiscountAmount(BigDecimal.ZERO);
        sale.setTotalAmount(total);

        sale.addItem(new SaleItem(m1, m1.getName(), q1, m1.getSellingPrice(), sub1));
        sale.addItem(new SaleItem(m2, m2.getName(), q2, m2.getSellingPrice(), sub2));

        Sale saved = saleRepository.save(sale);

        if (customer != null) {
            customer.setTotalPurchases(customer.getTotalPurchases().add(total));
            customerRepository.save(customer);
        }
    }
}
