package com.serviscep.e2e;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.serviscep.entity.Kullanici;
import com.serviscep.entity.Rol;
import com.serviscep.entity.enums.RolAdi;
import com.serviscep.repository.KullaniciRepository;
import com.serviscep.repository.RolRepository;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.openqa.selenium.By;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SeleniumE2ETests {

    private static final String PASSWORD = "SeleniumTest123!";
    private static final Duration WAIT_TIMEOUT = Duration.ofSeconds(15);

    @LocalServerPort
    private int backendPort;

    @Autowired
    private KullaniciRepository kullaniciRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private WebDriver driver;
    private WebDriverWait wait;
    private Process viteProcess;
    private String frontendUrl;
    private String managerEmail;
    private String technicianEmail;
    private Long technicianId;

    @BeforeAll
    void startFrontend() throws Exception {
        int vitePort = findAvailablePort();
        frontendUrl = "http://127.0.0.1:" + vitePort;
        Path frontendDirectory = Path.of(System.getProperty("user.dir"), "frontend")
                .toAbsolutePath().normalize();
        ProcessBuilder processBuilder;
        if (System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT).contains("win")) {
            processBuilder = new ProcessBuilder(
                    "cmd.exe", "/d", "/c", "npm.cmd", "run", "dev", "--",
                    "--host", "127.0.0.1", "--port", Integer.toString(vitePort), "--strictPort");
        } else {
            processBuilder = new ProcessBuilder(
                    "npm", "run", "dev", "--",
                    "--host", "127.0.0.1", "--port", Integer.toString(vitePort), "--strictPort");
        }
        processBuilder.directory(frontendDirectory.toFile());
        processBuilder.redirectErrorStream(true);
        processBuilder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        processBuilder.environment().put(
                "VITE_API_PROXY_TARGET", "http://127.0.0.1:" + backendPort);
        viteProcess = processBuilder.start();
        waitForFrontend();
    }

    @BeforeEach
    void startBrowserAndSeedStaffAccounts() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments(
                "--headless=new",
                "--no-sandbox",
                "--disable-dev-shm-usage",
                "--window-size=1440,1000");
        driver = new ChromeDriver(options);
        wait = new WebDriverWait(driver, WAIT_TIMEOUT);
        String suffix = UUID.randomUUID().toString().replace("-", "");
        managerEmail = "manager-" + suffix + "@example.test";
        technicianEmail = "technician-" + suffix + "@example.test";
        createStaff(managerEmail, RolAdi.YONETICI);
        technicianId = createStaff(technicianEmail, RolAdi.TEKNIK_PERSONEL);
    }

    @AfterEach
    void stopBrowser() {
        if (driver != null) {
            driver.quit();
        }
    }

    @AfterAll
    void stopFrontend() {
        if (viteProcess != null) {
            viteProcess.destroy();
            try {
                if (!viteProcess.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)) {
                    viteProcess.destroyForcibly();
                }
            } catch (InterruptedException exception) {
                viteProcess.destroyForcibly();
                Thread.currentThread().interrupt();
            }
        }
    }

    @Test
    void customerCanRegisterLoginAddDeviceCreateRequestAndViewIt() {
        String email = uniqueEmail("customer");
        registerCustomer(email);
        assertTrue(wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//*[contains(text(),'Merhaba,')]"))).isDisplayed());
        logout();
        login(email);

        clickText("devices");
        select("cihazTuru", "TELEFON");
        fill("marka", "TestMarka");
        fill("model", "TestModel");
        clickButton("save-device");
        awaitSuccess();
        WebElement deviceItem = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector(".device-list .device-item")));
        assertTrue(deviceItem.getText().contains("TestMarka TestModel"));

        clickText("customer-requests");
        selectFirstDevice();
        fill("arizaAciklamasi", "E2E test arızası " + UUID.randomUUID());
        clickButton("create-request");
        awaitSuccess();
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector(".request-list .request-card")));
        assertTrue(driver.findElement(By.cssSelector(".request-list"))
                .getText().contains("E2E test arızası"));
    }

    @Test
    void customerCannotViewAnotherCustomersServiceRequest() {
        String firstCustomer = uniqueEmail("owner");
        registerCustomer(firstCustomer);
        clickText("devices");
        createDevice("OwnerDevice");
        clickText("customer-requests");
        selectFirstDevice();
        String requestDescription = "Private request " + UUID.randomUUID();
        fill("arizaAciklamasi", requestDescription);
        clickButton("create-request");
        awaitSuccess();
        WebElement requestCard = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector(".request-list .request-card")));
        String requestNo = requestCard.findElement(By.tagName("strong")).getText();
        long requestId = findRequestId(requestDescription);

        logout();
        String secondCustomer = uniqueEmail("other");
        registerCustomer(secondCustomer);
        clickText("customer-requests");
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(".empty-state")));
        assertTrue(driver.findElements(By.cssSelector(".request-card")).stream()
                .noneMatch(card -> card.getText().contains(requestNo)));
        assertEquals(404, requestStatusAsCurrentUser(requestId));
    }

    @Test
    void managerAssignsRequestAndTechnicianUpdatesServiceStatusAndRepair() {
        String customerEmail = uniqueEmail("flow-customer");
        registerCustomer(customerEmail);
        clickText("devices");
        createDevice("FlowDevice");
        clickText("customer-requests");
        selectFirstDevice();
        fill("arizaAciklamasi", "End-to-end repair " + UUID.randomUUID());
        clickButton("create-request");
        awaitSuccess();
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector(".request-list .request-card")));

        logout();
        login(managerEmail);
        assertEquals(2, driver.findElements(By.cssSelector(".main-nav .nav-item")).size());
        clickText("manager-requests");
        WebElement managerCard = wait.until(driver -> driver.findElements(
                        By.cssSelector(".manager-card")).stream()
                .filter(card -> card.getText().contains("End-to-end repair"))
                .findFirst()
                .orElse(null));
        managerCard.findElement(By.cssSelector("input[name='teknikPersonelId']"))
                .sendKeys(technicianId.toString());
        managerCard.findElement(By.cssSelector(".assign-form button")).click();
        awaitSuccess();

        logout();
        login(technicianEmail);
        assertEquals(2, driver.findElements(By.cssSelector(".main-nav .nav-item")).size());
        clickText("assigned-work");
        WebElement technicianCard = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector(".technician-list .panel")));
        assertTrue(technicianCard.getText().contains("End-to-end repair"));
        Select status = new Select(technicianCard.findElement(
                By.cssSelector("select[name='yeniDurum']")));
        status.selectByValue("INCELEMEDE");
        technicianCard.findElement(By.cssSelector(".status-form button")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector(".status-incelemede")));
        status = new Select(driver.findElement(By.cssSelector("select[name='yeniDurum']")));
        status.selectByValue("ONARIMDA");
        driver.findElement(By.cssSelector(".status-form button")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector(".status-onarimda")));
        fill("arizaTespit", "Ekran bağlantısı gevşek");
        fill("yapilanIslem", "Bağlantı sabitlendi");
        fill("maliyet", "150");
        clickButton("save-repair");
        awaitSuccess();
    }

    @Test
    void unauthenticatedAndWrongRoleUsersCannotAccessProtectedOperations() {
        driver.get(frontendUrl);
        assertTrue(wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector(".auth-card h2"))).isDisplayed());
        assertEquals(401, fetchStatus("/api/cihazlar", null));
        assertEquals(401, fetchStatus("/api/yonetici/servis-talepleri", null));

        String customerEmail = uniqueEmail("restricted");
        registerCustomer(customerEmail);
        assertEquals(3, driver.findElements(By.cssSelector(".main-nav .nav-item")).size());
        assertEquals(403, fetchStatus("/api/yonetici/servis-talepleri", getToken()));
        assertEquals(403, fetchStatus("/api/teknik-personel/servis-talepleri", getToken()));

        logout();
        login(managerEmail);
        assertEquals(403, fetchStatus("/api/cihazlar", getToken()));
        assertEquals(403, fetchStatus("/api/teknik-personel/servis-talepleri", getToken()));
    }

    private Long createStaff(String email, RolAdi roleName) {
        Rol role = rolRepository.findByRolAdi(roleName).orElseThrow();
        Kullanici user = new Kullanici(
                "E2E",
                roleName.name(),
                email,
                passwordEncoder.encode(PASSWORD),
                role);
        return kullaniciRepository.saveAndFlush(user).getId();
    }

    private void registerCustomer(String email) {
        driver.get(frontendUrl);
        wait.until(ExpectedConditions.elementToBeClickable(
                By.cssSelector(".auth-switch button"))).click();
        fill("ad", "E2E");
        fill("soyad", "Müşteri");
        fill("email", email);
        fill("sifre", PASSWORD);
        clickButton("register");
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//*[contains(text(),'Merhaba,')]")));
    }

    private void login(String email) {
        driver.get(frontendUrl);
        fill("email", email);
        fill("sifre", PASSWORD);
        clickButton("login");
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//*[contains(text(),'Merhaba,')]")));
    }

    private void logout() {
        clickButton("logout");
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector(".auth-card h2")));
    }

    private void createDevice(String model) {
        select("cihazTuru", "TELEFON");
        fill("marka", "E2E Marka");
        fill("model", model);
        clickButton("save-device");
        awaitSuccess();
    }

    private void awaitSuccess() {
        WebElement notice = wait.until(driver -> {
            var notices = driver.findElements(By.cssSelector(".notice-success, .notice-error"));
            return notices.isEmpty() ? null : notices.get(0);
        });
        assertTrue(notice.getAttribute("class").contains("notice-success"),
                "The operation failed: " + notice.getText());
    }

    private void clickText(String text) {
        String selector = switch (text) {
            case "devices", "manager-requests", "assigned-work" ->
                    ".main-nav .nav-item:nth-child(2)";
            case "customer-requests" -> ".main-nav .nav-item:nth-child(3)";
            default -> throw new IllegalArgumentException("Unknown navigation key.");
        };
        wait.until(ExpectedConditions.elementToBeClickable(By.cssSelector(selector))).click();
    }

    private void clickButton(String text) {
        String selector = switch (text) {
            case "register", "login" -> ".auth-card form button";
            case "logout" -> ".logout-button";
            case "save-device" -> ".two-column > .panel:first-child form button";
            case "create-request" -> ".request-layout > .panel:first-child form button";
            case "save-repair" -> ".repair-form button";
            default -> throw new IllegalArgumentException("Unknown action key.");
        };
        wait.until(ExpectedConditions.elementToBeClickable(By.cssSelector(selector))).click();
    }

    private void fill(String name, String value) {
        WebElement input = wait.until(ExpectedConditions.elementToBeClickable(
                By.cssSelector("[name='" + name + "']")));
        input.clear();
        input.sendKeys(value);
    }

    private void select(String name, String value) {
        new Select(wait.until(ExpectedConditions.elementToBeClickable(
                By.cssSelector("select[name='" + name + "']")))).selectByValue(value);
    }

    private void selectFirstDevice() {
        WebElement element = wait.until(driver -> {
            WebElement select = driver.findElement(By.cssSelector("select[name='cihazId']"));
            return select.findElements(By.tagName("option")).size() > 1 ? select : null;
        });
        new Select(element).selectByIndex(1);
    }

    private String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.test";
    }

    private String getToken() {
        return (String) ((org.openqa.selenium.JavascriptExecutor) driver)
                .executeScript("return window.localStorage.getItem('serviscep.access-token');");
    }

    private int fetchStatus(String path, String token) {
        return ((Number) ((org.openqa.selenium.JavascriptExecutor) driver).executeAsyncScript(
                "const [path, token, done] = arguments;"
                        + "const headers = token ? {Authorization: `Bearer ${token}`} : {};"
                        + "fetch(path, {headers}).then(response => done(response.status))"
                        + ".catch(() => done(0));",
                path,
                token)).intValue();
    }

    private int requestStatusAsCurrentUser(long requestId) {
        return ((Number) ((org.openqa.selenium.JavascriptExecutor) driver).executeAsyncScript(
                "const [requestId, done] = arguments;"
                        + "const token = window.localStorage.getItem('serviscep.access-token');"
                        + "fetch(`/api/servis-talepleri/${requestId}`, {headers: {Authorization:"
                        + " `Bearer ${token}`}}).then(response => done(response.status))"
                        + ".catch(() => done(0));",
                requestId)).intValue();
    }

    private long findRequestId(String description) {
        // The unique description is searched via the customer's authenticated REST response.
        String token = getToken();
        Object id = ((org.openqa.selenium.JavascriptExecutor) driver).executeAsyncScript(
                "const [description, token, done] = arguments;"
                        + "fetch('/api/servis-talepleri', {headers: {Authorization:"
                        + " `Bearer ${token}`}}).then(response => response.json())"
                        + ".then(requests => done(requests.find(r =>"
                        + " r.arizaAciklamasi === description)?.id ?? null))"
                        + ".catch(() => done(null));",
                description,
                token);
        assertTrue(id instanceof Number, "Created request should be returned to its owner.");
        return ((Number) id).longValue();
    }

    private int findAvailablePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private void waitForFrontend() throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(45).toNanos();
        while (System.nanoTime() < deadline) {
            if (!viteProcess.isAlive()) {
                throw new IllegalStateException("Vite frontend process exited before becoming ready.");
            }
            try (Socket socket = new Socket("127.0.0.1", URI.create(frontendUrl).getPort())) {
                socket.setSoTimeout(2000);
                OutputStream output = socket.getOutputStream();
                output.write(("GET / HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: close\r\n\r\n")
                        .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                output.flush();
                try (BufferedReader input = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(),
                                java.nio.charset.StandardCharsets.US_ASCII))) {
                    String statusLine = input.readLine();
                    if (statusLine != null && statusLine.contains(" 200 ")) {
                        return;
                    }
                }
            } catch (IOException exception) {
                Thread.sleep(250);
            }
        }
        viteProcess.destroyForcibly();
        throw new IllegalStateException("Vite frontend did not become ready in time.");
    }
}
