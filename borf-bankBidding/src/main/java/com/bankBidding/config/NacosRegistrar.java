package com.bankBidding.config;

import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.PropertyKeyConst;
import com.alibaba.nacos.api.naming.NamingService;
import com.alibaba.nacos.api.naming.pojo.Instance;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * 把本服务注册到 Nacos（nacos-client 3.0.3）。
 *
 * <p>为什么不用 Spring Cloud Alibaba：它的 2.x 只适配 Spring Boot 2.x，
 * 与本项目的 Boot 3.5 不兼容，因此直接使用官方客户端。
 *
 * <p>策略：
 * <ul>
 *   <li>注册在后台线程进行，不阻塞应用启动；</li>
 *   <li>先做一次 TCP 探测，nacos 不可达就跳过（只记一条告警），每 15 秒重试一次，
 *       避免客户端在服务端不可用时反复抛内部异常刷日志；</li>
 *   <li>注册失败不影响业务接口。</li>
 * </ul>
 */
@Component
public class NacosRegistrar {

    private static final Logger log = LoggerFactory.getLogger(NacosRegistrar.class);
    private static final long RETRY_MS = 15_000L;

    private final AppProperties props;

    @Value("${server.port:8091}")
    private int serverPort;

    @Value("${server.servlet.context-path:}")
    private String contextPath;

    @Value("${spring.application.name:borf-bankBidding}")
    private String appName;

    private volatile NamingService namingService;
    private volatile Instance registeredInstance;
    private volatile String registeredService;
    private volatile String registeredGroup;
    private volatile boolean stopped = false;
    private volatile boolean warned = false;

    public NacosRegistrar(AppProperties props) {
        this.props = props;
    }

    @PostConstruct
    public void register() {
        AppProperties.Nacos cfg = props.getNacos();
        if (cfg == null || !cfg.isEnabled()) {
            log.info("Nacos 注册已关闭（app.nacos.enabled=false）");
            return;
        }
        Thread t = new Thread(this::registerLoop, "nacos-registrar");
        t.setDaemon(true);
        t.start();
    }

    private void registerLoop() {
        AppProperties.Nacos cfg = props.getNacos();
        String serviceName = isBlank(cfg.getServiceName()) ? appName : cfg.getServiceName();
        String group = isBlank(cfg.getGroup()) ? "DEFAULT_GROUP" : cfg.getGroup();
        while (!stopped) {
            if (!reachable(cfg.getServerAddr())) {
                if (!warned) {
                    warned = true;
                    log.warn("Nacos {} 暂不可达，将每 {} 秒重试（不影响服务启动与业务接口）",
                            cfg.getServerAddr(), RETRY_MS / 1000);
                }
                sleep();
                continue;
            }
            try {
                Properties p = new Properties();
                p.put(PropertyKeyConst.SERVER_ADDR, cfg.getServerAddr());
                if (!isBlank(cfg.getUsername())) {
                    p.put(PropertyKeyConst.USERNAME, cfg.getUsername());
                    p.put(PropertyKeyConst.PASSWORD, cfg.getPassword());
                }
                if (!isBlank(cfg.getNamespace())) {
                    p.put(PropertyKeyConst.NAMESPACE, cfg.getNamespace());
                }
                namingService = NacosFactory.createNamingService(p);

                Instance inst = new Instance();
                inst.setIp(isBlank(cfg.getIp()) ? localIp() : cfg.getIp());
                inst.setPort(serverPort);
                inst.setServiceName(serviceName);
                inst.setClusterName(isBlank(cfg.getClusterName()) ? "DEFAULT" : cfg.getClusterName());
                inst.setEphemeral(true);
                Map<String, String> meta = new HashMap<>();
                if (cfg.getMetadata() != null) {
                    meta.putAll(cfg.getMetadata());
                }
                meta.putIfAbsent("context-path", contextPath);
                meta.putIfAbsent("app", appName);
                inst.setMetadata(meta);

                namingService.registerInstance(serviceName, group, inst);
                registeredInstance = inst;
                registeredService = serviceName;
                registeredGroup = group;
                log.info("已注册到 Nacos：{}:{}  服务名={}  分组={}  服务端={}",
                        inst.getIp(), inst.getPort(), serviceName, group, cfg.getServerAddr());
                return;
            } catch (Exception e) {
                log.warn("Nacos 注册失败，{} 秒后重试：{}", RETRY_MS / 1000, e.getMessage());
                sleep();
            }
        }
    }

    @PreDestroy
    public void deregister() {
        stopped = true;
        NamingService ns = namingService;
        if (ns == null || registeredInstance == null) {
            return;
        }
        try {
            ns.deregisterInstance(registeredService, registeredGroup, registeredInstance);
            ns.shutDown();
            log.info("已从 Nacos 注销：{}", registeredService);
        } catch (Exception e) {
            log.warn("Nacos 注销失败：{}", e.getMessage());
        }
    }

    /** 先探测 TCP，避免 nacos 客户端在服务端不可达时反复抛内部异常。 */
    private boolean reachable(String serverAddr) {
        if (isBlank(serverAddr)) {
            return false;
        }
        try {
            String addr = serverAddr.split(",")[0].trim();
            int idx = addr.lastIndexOf(':');
            String host = idx > 0 ? addr.substring(0, idx) : addr;
            int port = idx > 0 ? Integer.parseInt(addr.substring(idx + 1)) : 8848;
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(host, port), 1000);
                return true;
            }
        } catch (Exception e) {
            return false;
        }
    }

    private void sleep() {
        try {
            Thread.sleep(RETRY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            stopped = true;
        }
    }

    /** 取本机非回环的 IPv4 地址；取不到时退回 localhost。 */
    private String localIp() {
        try {
            Enumeration<NetworkInterface> nis = NetworkInterface.getNetworkInterfaces();
            while (nis.hasMoreElements()) {
                NetworkInterface ni = nis.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) {
                    continue;
                }
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}