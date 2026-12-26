package lcmc.vm.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import lcmc.common.domain.XMLTools;
import lombok.SneakyThrows;

class VMCreatorDomainXmlTest {

    private final VMCreator vmCreator = new VMCreator();
    private final Document document = createDocument();

    @Test
    void shouldCreateDomainWithBasicParameters() {
        vmCreator.init(document, fullParameters());

        final Element domain = vmCreator.createDomain("uuid-1", "dom1", false, "kvm");

        assertThat(domain.getAttribute("type")).isEqualTo("kvm");
        assertThat(text("domain/uuid")).isEqualTo("uuid-1");
        assertThat(text("domain/name")).isEqualTo("dom1");
        assertThat(text("domain/memory")).isEqualTo("524288");
        assertThat(text("domain/currentMemory")).isEqualTo("262144");
        assertThat(text("domain/vcpu")).isEqualTo("2");
        assertThat(text("domain/bootloader")).isEqualTo("/usr/bin/pygrub");
        assertThat(text("domain/on_poweroff")).isEqualTo("destroy");
        assertThat(text("domain/on_reboot")).isEqualTo("restart");
        assertThat(text("domain/on_crash")).isEqualTo("preserve");
        assertThat(text("domain/devices/emulator")).isEqualTo("/usr/bin/kvm");
        assertThat(nodes("domain/devices/console").getLength()).isZero();
    }

    @Test
    void shouldCreateOsSection() {
        vmCreator.init(document, fullParameters());

        vmCreator.createDomain("uuid-1", "dom1", false, "kvm");

        final Element type = (Element) nodes("domain/os/type").item(0);
        assertThat(type.getTextContent()).isEqualTo("hvm");
        assertThat(type.getAttribute("arch")).isEqualTo("x86_64");
        assertThat(type.getAttribute("machine")).isEqualTo("pc-1.0");
        assertThat(text("domain/os/init")).isEqualTo("/sbin/init");
        final NodeList boots = nodes("domain/os/boot");
        assertThat(boots.getLength()).isEqualTo(2);
        assertThat(((Element) boots.item(0)).getAttribute("dev")).isEqualTo("hd");
        assertThat(((Element) boots.item(1)).getAttribute("dev")).isEqualTo("cdrom");
    }

    @Test
    void shouldOmitBlankInitAndSecondBootDevice() {
        final Map<String, String> parameters = fullParameters();
        parameters.put(VMParams.VM_PARAM_INIT, " ");
        parameters.put(VMParams.VM_PARAM_BOOT_2, "");
        vmCreator.init(document, parameters);

        vmCreator.createDomain("uuid-1", "dom1", false, "kvm");

        assertThat(nodes("domain/os/init").getLength()).isZero();
        assertThat(nodes("domain/os/boot").getLength()).isEqualTo(1);
    }

    @Test
    void shouldCreateOnlyEnabledFeatures() {
        vmCreator.init(document, fullParameters());

        vmCreator.createDomain("uuid-1", "dom1", false, "kvm");

        assertThat(childNames("domain/features")).isEqualTo("acpi pae");
    }

    @Test
    void shouldOmitFeaturesWhenNoneEnabled() {
        final Map<String, String> parameters = fullParameters();
        parameters.put(VMParams.VM_PARAM_ACPI, "False");
        parameters.put(VMParams.VM_PARAM_PAE, "False");
        vmCreator.init(document, parameters);

        vmCreator.createDomain("uuid-1", "dom1", false, "kvm");

        assertThat(nodes("domain/features").getLength()).isZero();
    }

    @Test
    void shouldCreateClockWithTimers() {
        vmCreator.init(document, fullParameters());

        vmCreator.createDomain("uuid-1", "dom1", false, "kvm");

        assertThat(((Element) nodes("domain/clock").item(0)).getAttribute("offset")).isEqualTo("utc");
        final NodeList timers = nodes("domain/clock/timer");
        assertThat(timers.getLength()).isEqualTo(3);
        assertThat(((Element) timers.item(0)).getAttribute("name")).isEqualTo("pit");
        assertThat(((Element) timers.item(0)).getAttribute("tickpolicy")).isEqualTo("delay");
        assertThat(((Element) timers.item(1)).getAttribute("name")).isEqualTo("rtc");
        assertThat(((Element) timers.item(1)).getAttribute("tickpolicy")).isEqualTo("catchup");
        assertThat(((Element) timers.item(2)).getAttribute("name")).isEqualTo("hpet");
        assertThat(((Element) timers.item(2)).getAttribute("present")).isEqualTo("no");
    }

    @Test
    void shouldCreateCpuMatchNode() {
        vmCreator.init(document, fullParameters());

        vmCreator.createDomain("uuid-1", "dom1", false, "kvm");

        assertThat(((Element) nodes("domain/cpu").item(0)).getAttribute("match")).isEqualTo("exact");
        assertThat(text("domain/cpu/model")).isEqualTo("core2duo");
        assertThat(text("domain/cpu/vendor")).isEqualTo("Intel");
        final Element topology = (Element) nodes("domain/cpu/topology").item(0);
        assertThat(topology.getAttribute("sockets")).isEqualTo("1");
        assertThat(topology.getAttribute("cores")).isEqualTo("2");
        assertThat(topology.hasAttribute("threads")).isFalse();
        final NodeList features = nodes("domain/cpu/feature");
        assertThat(features.getLength()).isEqualTo(2);
        assertThat(((Element) features.item(0)).getAttribute("name")).isEqualTo("lahf_lm");
        assertThat(((Element) features.item(0)).getAttribute("policy")).isEqualTo("require");
        assertThat(((Element) features.item(1)).getAttribute("name")).isEqualTo("vmx");
    }

    @Test
    void shouldOmitCpuNodeWhenNoCpuParametersAreSet() {
        final Map<String, String> parameters = fullParameters();
        parameters.put(VMParams.VM_PARAM_CPU_MATCH, "");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_MODEL, "");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_VENDOR, "");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_TOPOLOGY_SOCKETS, "");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_TOPOLOGY_CORES, "");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_FEATURES, "");
        vmCreator.init(document, parameters);

        vmCreator.createDomain("uuid-1", "dom1", false, "kvm");

        assertThat(nodes("domain/cpu").getLength()).isZero();
    }

    @Test
    void shouldAddConsoleWhenNeeded() {
        vmCreator.init(document, fullParameters());

        vmCreator.createDomain("uuid-1", "dom1", true, "lxc");

        assertThat(((Element) nodes("domain/devices/console").item(0)).getAttribute("type")).isEqualTo("pty");
        assertThat(text("domain/devices/emulator")).isEqualTo("/usr/bin/kvm");
    }

    @Test
    void shouldOmitDevicesWithoutEmulatorAndConsole() {
        final Map<String, String> parameters = fullParameters();
        parameters.remove(VMParams.VM_PARAM_EMULATOR);
        parameters.remove(VMParams.VM_PARAM_VCPU);
        parameters.remove(VMParams.VM_PARAM_BOOTLOADER);
        parameters.remove(VMParams.VM_PARAM_ON_POWEROFF);
        vmCreator.init(document, parameters);

        vmCreator.createDomain("uuid-1", "dom1", false, "kvm");

        assertThat(nodes("domain/devices").getLength()).isZero();
        assertThat(nodes("domain/vcpu").getLength()).isZero();
        assertThat(nodes("domain/bootloader").getLength()).isZero();
        assertThat(nodes("domain/on_poweroff").getLength()).isZero();
    }

    @Test
    void shouldModifyTextAndAttributeValues() {
        final Node domain = existingDomain();
        final Map<String, String> parameters = fullParameters();
        parameters.put(VMParams.VM_PARAM_MEMORY, "1048576");
        parameters.put(VMParams.VM_PARAM_VCPU, "4");
        parameters.put(VMParams.VM_PARAM_BOOT, "network");
        parameters.put(VMParams.VM_PARAM_BOOT_2, "");
        parameters.put(VMParams.VM_PARAM_TYPE_ARCH, "i686");
        parameters.put(VMParams.VM_PARAM_TYPE_MACHINE, "pc-2.0");
        parameters.put(VMParams.VM_PARAM_EMULATOR, "/usr/bin/qemu");
        parameters.put(VMParams.VM_PARAM_CLOCK_OFFSET, "localtime");
        parameters.put("unknown-param", "ignored");
        vmCreator.init(document, parameters);

        vmCreator.modifyDomain(domain);

        assertThat(text("domain/memory")).isEqualTo("1048576");
        assertThat(text("domain/vcpu")).isEqualTo("4");
        assertThat(nodes("domain/os/boot").getLength()).isEqualTo(1);
        assertThat(((Element) nodes("domain/os/boot").item(0)).getAttribute("dev")).isEqualTo("network");
        final Element type = (Element) nodes("domain/os/type").item(0);
        assertThat(type.getAttribute("arch")).isEqualTo("i686");
        assertThat(type.getAttribute("machine")).isEqualTo("pc-2.0");
        assertThat(type.getTextContent()).isEqualTo("hvm");
        assertThat(text("domain/devices/emulator")).isEqualTo("/usr/bin/qemu");
        assertThat(nodes("domain/clock").getLength()).isEqualTo(1);
        assertThat(((Element) nodes("domain/clock").item(0)).getAttribute("offset")).isEqualTo("localtime");
        assertThat(nodes("domain/clock/timer").getLength()).isEqualTo(3);
    }

    @Test
    void shouldNotCreateElementsMissingFromExistingDomain() {
        final Node domain = existingDomain();
        vmCreator.init(document, fullParameters());

        vmCreator.modifyDomain(domain);

        assertThat(nodes("domain/currentMemory").getLength()).isZero();
        assertThat(nodes("domain/bootloader").getLength()).isZero();
        assertThat(nodes("domain/os/init").getLength()).isZero();
    }

    @Test
    void shouldAddTextToEmptyElement() {
        final Node domain = existingDomain();
        final Map<String, String> parameters = fullParameters();
        parameters.put(VMParams.VM_PARAM_LOADER, "/usr/share/ovmf/OVMF.fd");
        vmCreator.init(document, parameters);

        vmCreator.modifyDomain(domain);

        assertThat(text("domain/os/loader")).isEqualTo("/usr/share/ovmf/OVMF.fd");
    }

    @Test
    void shouldAddSecondBootDevice() {
        final Node domain = existingDomain();
        vmCreator.init(document, fullParameters());

        vmCreator.modifyDomain(domain);

        final NodeList boots = nodes("domain/os/boot");
        assertThat(boots.getLength()).isEqualTo(2);
        assertThat(((Element) boots.item(0)).getAttribute("dev")).isEqualTo("hd");
        assertThat(((Element) boots.item(1)).getAttribute("dev")).isEqualTo("cdrom");
    }

    @Test
    void shouldReplaceExistingSecondBootDevice() {
        final Node domain = existingDomain();
        addSecondBootDevice("cdrom");
        final Map<String, String> parameters = fullParameters();
        parameters.put(VMParams.VM_PARAM_BOOT_2, "network");
        vmCreator.init(document, parameters);

        vmCreator.modifyDomain(domain);

        final NodeList boots = nodes("domain/os/boot");
        assertThat(boots.getLength()).isEqualTo(2);
        assertThat(((Element) boots.item(1)).getAttribute("dev")).isEqualTo("network");
    }

    @Test
    void shouldRemoveExistingSecondBootDevice() {
        final Node domain = existingDomain();
        addSecondBootDevice("cdrom");
        final Map<String, String> parameters = fullParameters();
        parameters.put(VMParams.VM_PARAM_BOOT_2, "");
        vmCreator.init(document, parameters);

        vmCreator.modifyDomain(domain);

        assertThat(nodes("domain/os/boot").getLength()).isEqualTo(1);
        assertThat(((Element) nodes("domain/os/boot").item(0)).getAttribute("dev")).isEqualTo("hd");
    }

    @Test
    void shouldRecreateFeaturesAndCpuNodes() {
        final Node domain = existingDomain();
        final Map<String, String> parameters = fullParameters();
        parameters.put(VMParams.VM_PARAM_ACPI, "False");
        parameters.put(VMParams.VM_PARAM_APIC, "True");
        parameters.put(VMParams.VM_PARAM_PAE, "False");
        parameters.put(VMParams.VM_PARAM_HAP, "True");
        parameters.put(VMParams.VM_PARAM_CPU_MATCH, "minimum");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_MODEL, "qemu64");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_VENDOR, "");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_TOPOLOGY_SOCKETS, "");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_TOPOLOGY_CORES, "");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_FEATURES, "");
        vmCreator.init(document, parameters);

        vmCreator.modifyDomain(domain);

        assertThat(nodes("domain/features").getLength()).isEqualTo(1);
        assertThat(childNames("domain/features")).isEqualTo("apic hap");
        assertThat(nodes("domain/cpu").getLength()).isEqualTo(1);
        final Element cpu = (Element) nodes("domain/cpu").item(0);
        assertThat(cpu.getAttribute("match")).isEqualTo("minimum");
        assertThat(childNames("domain/cpu")).isEqualTo("model");
        assertThat(text("domain/cpu/model")).isEqualTo("qemu64");
    }

    private void addSecondBootDevice(final String dev) {
        final Element os = (Element) nodes("domain/os").item(0);
        ((Element) os.appendChild(document.createElement("boot"))).setAttribute("dev", dev);
    }

    private Node existingDomain() {
        final Element domain = (Element) document.appendChild(document.createElement("domain"));
        appendText(domain, "memory", "524288");
        appendText(domain, "vcpu", "1");
        final Element os = (Element) domain.appendChild(document.createElement("os"));
        final Element type = appendText(os, "type", "hvm");
        type.setAttribute("arch", "x86_64");
        type.setAttribute("machine", "pc-1.0");
        os.appendChild(document.createElement("loader"));
        ((Element) os.appendChild(document.createElement("boot"))).setAttribute("dev", "hd");
        final Element features = (Element) domain.appendChild(document.createElement("features"));
        features.appendChild(document.createElement("acpi"));
        ((Element) domain.appendChild(document.createElement("cpu"))).setAttribute("match", "exact");
        ((Element) domain.appendChild(document.createElement("clock"))).setAttribute("offset", "utc");
        final Node devices = domain.appendChild(document.createElement("devices"));
        appendText(devices, "emulator", "/usr/bin/kvm");
        return domain;
    }

    private Element appendText(final Node parent, final String name, final String text) {
        final Element element = (Element) parent.appendChild(document.createElement(name));
        element.appendChild(document.createTextNode(text));
        return element;
    }

    private Map<String, String> fullParameters() {
        final Map<String, String> parameters = new HashMap<>();
        parameters.put(VMParams.VM_PARAM_MEMORY, "524288");
        parameters.put(VMParams.VM_PARAM_CURRENTMEMORY, "262144");
        parameters.put(VMParams.VM_PARAM_VCPU, "2");
        parameters.put(VMParams.VM_PARAM_BOOTLOADER, "/usr/bin/pygrub");
        parameters.put(VMParams.VM_PARAM_TYPE, "hvm");
        parameters.put(VMParams.VM_PARAM_TYPE_ARCH, "x86_64");
        parameters.put(VMParams.VM_PARAM_TYPE_MACHINE, "pc-1.0");
        parameters.put(VMParams.VM_PARAM_INIT, "/sbin/init");
        parameters.put(VMParams.VM_PARAM_BOOT, "hd");
        parameters.put(VMParams.VM_PARAM_BOOT_2, "cdrom");
        parameters.put(VMParams.VM_PARAM_LOADER, "");
        parameters.put(VMParams.VM_PARAM_ACPI, "True");
        parameters.put(VMParams.VM_PARAM_APIC, "False");
        parameters.put(VMParams.VM_PARAM_PAE, "True");
        parameters.put(VMParams.VM_PARAM_CLOCK_OFFSET, "utc");
        parameters.put(VMParams.VM_PARAM_CPU_MATCH, "exact");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_MODEL, "core2duo");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_VENDOR, "Intel");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_TOPOLOGY_SOCKETS, "1");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_TOPOLOGY_CORES, "2");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_TOPOLOGY_THREADS, "");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_FEATURE_POLICY, "require");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_FEATURES, "lahf_lm  vmx");
        parameters.put(VMParams.VM_PARAM_ON_POWEROFF, "destroy");
        parameters.put(VMParams.VM_PARAM_ON_REBOOT, "restart");
        parameters.put(VMParams.VM_PARAM_ON_CRASH, "preserve");
        parameters.put(VMParams.VM_PARAM_EMULATOR, "/usr/bin/kvm");
        return parameters;
    }

    private String childNames(final String path) {
        final NodeList children = nodes(path).item(0).getChildNodes();
        final StringBuilder names = new StringBuilder();
        for (int i = 0; i < children.getLength(); i++) {
            if (names.length() > 0) {
                names.append(' ');
            }
            names.append(children.item(i).getNodeName());
        }
        return names.toString();
    }

    private String text(final String path) {
        return XMLTools.getText(nodes(path).item(0));
    }

    @SneakyThrows
    private NodeList nodes(final String path) {
        return (NodeList) XPathFactory.newInstance().newXPath().evaluate(path, document, XPathConstants.NODESET);
    }

    @SneakyThrows
    private Document createDocument() {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
    }
}
