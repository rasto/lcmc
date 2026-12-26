package lcmc.vm.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.google.common.base.Charsets;
import com.google.common.io.Resources;

import lcmc.common.domain.StringValue;
import lcmc.common.domain.XMLTools;
import lcmc.host.domain.Host;
import lcmc.vm.domain.data.DiskData;
import lcmc.vm.domain.data.FilesystemData;
import lcmc.vm.domain.data.GraphicsData;
import lcmc.vm.domain.data.InterfaceData;
import lcmc.vm.domain.data.ParallelData;
import lcmc.vm.domain.data.SerialData;
import lcmc.vm.domain.data.VideoData;

@ExtendWith(MockitoExtension.class)
class VMParserTest {

    private final VMParser vmParser = new VMParser();
    private final Map<String, String> namesToConfigs = new HashMap<>();
    @Mock
    private Host host;

    @BeforeEach
    void setUp() {
        final Document document = XMLTools.getXMLDocument(readFile("lcmc/vm/domain/vms.xml"));
        final NodeList vmsChildren = XMLTools.getChildNode(document, "vms").getChildNodes();
        for (int i = 0; i < vmsChildren.getLength(); i++) {
            final Node node = vmsChildren.item(i);
            if ("vm".equals(node.getNodeName())) {
                if ("dom1".equals(XMLTools.getAttribute(node, "name"))) {
                    given(host.getName()).willReturn("host1");
                }
                vmParser.parseVM(node, host, namesToConfigs);
            }
        }
    }

    @Test
    void shouldCollectDomainNamesAndConfigs() {
        assertThat(vmParser.getDomainNames()).containsExactly("dom1", "dom2");
        assertThat(namesToConfigs).containsEntry("dom1", "/etc/libvirt/qemu/dom1.xml")
                                  .containsEntry("dom2", "/etc/xen/vm/dom2.xml");
        assertThat(vmParser.getConfigs()).containsExactlyInAnyOrder(new StringValue("/etc/libvirt/qemu/dom1.xml"),
                                                                    new StringValue("/etc/xen/vm/dom2.xml"));
        assertThat(vmParser.getNameFromConfig("/etc/xen/vm/dom2.xml")).isEqualTo("dom2");
        assertThat(vmParser.getNameFromConfig("/etc/xen/vm/unknown.xml")).isNull();
    }

    @Test
    void shouldParseRunningAndPausedStates() {
        assertThat(vmParser.isRunning("dom1")).isTrue();
        assertThat(vmParser.isSuspended("dom1")).isFalse();
        assertThat(vmParser.isRunning("dom2")).isTrue();
        assertThat(vmParser.isSuspended("dom2")).isTrue();
    }

    @Test
    void shouldReportUnknownDomainAsStopped() {
        assertThat(vmParser.isRunning("unknown")).isFalse();
        assertThat(vmParser.isSuspended("unknown")).isFalse();
        assertThat(vmParser.getRemotePort("unknown")).isEqualTo(-1);
        assertThat(vmParser.getDisks("unknown")).isEmpty();
    }

    @Test
    void shouldSetAutostartToHostNameAndVirshOptions() {
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_AUTOSTART)).isEqualTo("host1");
        assertThat(vmParser.getValue("dom2", VMParams.VM_PARAM_AUTOSTART)).isNull();
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_VIRSH_OPTIONS)).isEqualTo("-c qemu:///system");
    }

    @Test
    void shouldComputeRemotePortFromVncDisplayWithoutGraphicsPort() {
        assertThat(vmParser.getRemotePort("dom2")).isEqualTo(5902);
    }

    @Test
    void shouldTakeRemotePortFromVncGraphicsPort() {
        assertThat(vmParser.getRemotePort("dom1")).isEqualTo(5905);
    }

    @Test
    void shouldParseBasicDomainParameters() {
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_NAME)).isEqualTo("dom1");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_DOMAIN_TYPE)).isEqualTo("kvm");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_UUID)).isEqualTo("uuid-1");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_MEMORY)).isEqualTo("524288");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_CURRENTMEMORY)).isEqualTo("262144");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_VCPU)).isEqualTo("2");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_BOOTLOADER)).isEqualTo("/usr/bin/pygrub");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_ON_POWEROFF)).isEqualTo("destroy");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_ON_REBOOT)).isEqualTo("restart");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_ON_CRASH)).isEqualTo("preserve");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_EMULATOR)).isEqualTo("/usr/bin/kvm");
        assertThat(vmParser.getValue("dom2", VMParams.VM_PARAM_DOMAIN_TYPE)).isEqualTo("xen");
    }

    @Test
    void shouldParseOsSection() {
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_TYPE)).isEqualTo("hvm");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_TYPE_ARCH)).isEqualTo("x86_64");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_TYPE_MACHINE)).isEqualTo("pc-1.0");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_LOADER)).isEqualTo("/usr/share/ovmf/OVMF.fd");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_BOOT)).isEqualTo("hd");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_BOOT_2)).isEqualTo("cdrom");
        assertThat(vmParser.getValue("dom1", "kernel")).isEqualTo("/boot/vmlinuz");
    }

    @Test
    void shouldParseFeaturesClockAndCpu() {
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_ACPI)).isEqualTo("True");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_APIC)).isEqualTo("True");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_PAE)).isEqualTo("True");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_HAP)).isNull();
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_CLOCK_OFFSET)).isEqualTo("utc");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_CPU_MATCH)).isEqualTo("exact");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_CPUMATCH_MODEL)).isEqualTo("core2duo");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_CPUMATCH_VENDOR)).isEqualTo("Intel");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_CPUMATCH_TOPOLOGY_SOCKETS)).isEqualTo("1");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_CPUMATCH_TOPOLOGY_CORES)).isEqualTo("2");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_CPUMATCH_TOPOLOGY_THREADS)).isEqualTo("1");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_CPUMATCH_FEATURE_POLICY)).isEqualTo("require");
        assertThat(vmParser.getValue("dom1", VMParams.VM_PARAM_CPUMATCH_FEATURES)).isEqualTo("lahf_lm vmx");
    }

    @Test
    void shouldParseFileDisk() {
        final Map<String, DiskData> disks = vmParser.getDisks("dom1");

        assertThat(disks).containsOnlyKeys("vda", "hdc");
        final DiskData disk = disks.get("vda");
        assertThat(disk.getType()).isEqualTo("file");
        assertThat(disk.getSourceFile()).isEqualTo("/var/lib/libvirt/images/dom1.img");
        assertThat(disk.getTargetBusType()).isEqualTo("virtio/disk");
        assertThat(disk.getDriverName()).isEqualTo("qemu");
        assertThat(disk.getDriverType()).isEqualTo("raw");
        assertThat(disk.getDriverCache()).isEqualTo("none");
        assertThat(disk.isShareable()).isTrue();
        assertThat(disk.isReadonly()).isFalse();
    }

    @Test
    void shouldParseNetworkDiskWithHostsAndAuth() {
        final DiskData disk = vmParser.getDisks("dom1").get("hdc");

        assertThat(disk.getType()).isEqualTo("network");
        assertThat(disk.getSourceFile()).isNull();
        assertThat(disk.getSourceProtocol()).isEqualTo("rbd");
        assertThat(disk.getSourceName()).isEqualTo("pool/image");
        assertThat(disk.getSourceHostName()).isEqualTo("mon1, mon2");
        assertThat(disk.getSourceHostPort()).isEqualTo("6789, 6790");
        assertThat(disk.getAuthUsername()).isEqualTo("admin");
        assertThat(disk.getAuthSecretType()).isEqualTo("ceph");
        assertThat(disk.getAuthSecretUuid()).isEqualTo("secret-uuid");
        assertThat(disk.getTargetBusType()).isEqualTo("ide/cdrom");
        assertThat(disk.isReadonly()).isTrue();
        assertThat(disk.isShareable()).isFalse();
    }

    @Test
    void shouldCollectSourceFileDirectories() {
        assertThat(vmParser.getSourceFileDirs()).containsExactly("/var/lib/libvirt/images/");
    }

    @Test
    void shouldParseFilesystem() {
        final Map<String, FilesystemData> filesystems = vmParser.getFilesystems("dom1");

        assertThat(filesystems).containsOnlyKeys("/mnt/share");
        final FilesystemData filesystem = filesystems.get("/mnt/share");
        assertThat(filesystem.getType()).isEqualTo("mount");
        assertThat(filesystem.getSourceDir()).isEqualTo("/srv/share");
        assertThat(filesystem.getSourceName()).isNull();
    }

    @Test
    void shouldParseInterfacesAndCollectMacAddresses() {
        final Map<String, InterfaceData> interfaces = vmParser.getInterfaces("dom1");

        assertThat(interfaces).containsOnlyKeys("52:54:00:aa:bb:cc", "52:54:00:dd:ee:ff");
        final InterfaceData bridge = interfaces.get("52:54:00:aa:bb:cc");
        assertThat(bridge.getType()).isEqualTo("bridge");
        assertThat(bridge.getSourceBridge()).isEqualTo("br0");
        assertThat(bridge.getSourceNetwork()).isNull();
        assertThat(bridge.getTargetDev()).isEqualTo("vnet0");
        assertThat(bridge.getValue(InterfaceData.MODEL_TYPE).getValueForConfig()).isEqualTo("virtio");
        assertThat(bridge.getValue(InterfaceData.SCRIPT_PATH).getValueForConfig()).isEqualTo("/etc/qemu-ifup");
        assertThat(interfaces.get("52:54:00:dd:ee:ff").getSourceNetwork()).isEqualTo("default");
        assertThat(vmParser.getUsedMacAddresses()).containsExactlyInAnyOrder("52:54:00:aa:bb:cc", "52:54:00:dd:ee:ff");
    }

    @Test
    void shouldParseInputDevices() {
        assertThat(vmParser.getInputDevs("dom1")).containsOnlyKeys("tablet : usb", "mouse : ps2");
        assertThat(vmParser.getInputDevs("dom1").get("mouse : ps2").getBus()).isEqualTo("ps2");
    }

    @Test
    void shouldParseGraphicsDisplays() {
        final Map<String, GraphicsData> graphics = vmParser.getGraphicDisplays("dom1");

        assertThat(graphics).containsOnlyKeys("vnc : 5905", "sdl (:0.0)");
        final GraphicsData vnc = graphics.get("vnc : 5905");
        assertThat(vnc.getType()).isEqualTo("vnc");
        assertThat(vnc.getValue(GraphicsData.LISTEN).getValueForConfig()).isEqualTo("0.0.0.0");
        assertThat(vnc.getValue(GraphicsData.PASSWD).getValueForConfig()).isEqualTo("secret");
        assertThat(vnc.getValue(GraphicsData.KEYMAP).getValueForConfig()).isEqualTo("en-us");
        assertThat(graphics.get("sdl (:0.0)").getValue(GraphicsData.XAUTH).getValueForConfig())
                .isEqualTo("/root/.Xauthority");
    }

    @Test
    void shouldParseSoundAndVideo() {
        assertThat(vmParser.getSounds("dom1")).containsOnlyKeys("ac97");
        assertThat(vmParser.getSounds("dom1").get("ac97").getModel()).isEqualTo("ac97");

        final Map<String, VideoData> videos = vmParser.getVideos("dom1");
        assertThat(videos).containsOnlyKeys("cirrus");
        assertThat(videos.get("cirrus").getValue(VideoData.MODEL_VRAM).getValueForConfig()).isEqualTo("9216");
        assertThat(videos.get("cirrus").getValue(VideoData.MODEL_HEADS).getValueForConfig()).isEqualTo("1");
    }

    @Test
    void shouldParseSerialWithBindSource() {
        final Map<String, SerialData> serials = vmParser.getSerials("dom1");

        assertThat(serials).containsOnlyKeys("serial 0 / tcp");
        final SerialData serial = serials.get("serial 0 / tcp");
        assertThat(serial.getType()).isEqualTo("tcp");
        assertThat(serial.getValue(SerialData.BIND_SOURCE_HOST).getValueForConfig()).isEqualTo("127.0.0.1");
        assertThat(serial.getValue(SerialData.BIND_SOURCE_SERVICE).getValueForConfig()).isEqualTo("4555");
        assertThat(serial.getValue(SerialData.CONNECT_SOURCE_HOST).getValueForConfig()).isNull();
        assertThat(serial.getValue(SerialData.PROTOCOL_TYPE).getValueForConfig()).isEqualTo("telnet");
    }

    @Test
    void shouldParseParallelWithConnectSource() {
        final Map<String, ParallelData> parallels = vmParser.getParallels("dom1");

        assertThat(parallels).containsOnlyKeys("parallel 1 / tcp");
        final ParallelData parallel = parallels.get("parallel 1 / tcp");
        assertThat(parallel.getValue(ParallelData.CONNECT_SOURCE_MODE).getValueForConfig()).isEqualTo("connect");
        assertThat(parallel.getValue(ParallelData.CONNECT_SOURCE_HOST).getValueForConfig()).isEqualTo("10.0.0.1");
        assertThat(parallel.getValue(ParallelData.CONNECT_SOURCE_SERVICE).getValueForConfig()).isEqualTo("4556");
        assertThat(parallel.getValue(ParallelData.BIND_SOURCE_HOST).getValueForConfig()).isNull();
        assertThat(parallel.getValue(ParallelData.TARGET_PORT).getValueForConfig()).isEqualTo("1");
    }

    @Test
    void shouldIgnoreNullVmNode() {
        vmParser.parseVM(null, host, namesToConfigs);

        assertThat(vmParser.getDomainNames()).containsExactly("dom1", "dom2");
    }

    @Test
    void shouldStopParsingConfigWhenDomainNameDiffersFromVmName() {
        final Document document = XMLTools.getXMLDocument(
                "<vm name='other'><config><domain type='kvm'><name>renamed</name><uuid>uuid-3</uuid>"
                + "</domain></config></vm>");

        vmParser.parseVM(document.getDocumentElement(), host, namesToConfigs);

        assertThat(vmParser.getDomainNames()).contains("renamed");
        assertThat(vmParser.getValue("renamed", VMParams.VM_PARAM_UUID)).isNull();
        assertThat(namesToConfigs).containsEntry("other", "/etc/libvirt/qemu/other.xml");
    }

    @Test
    void shouldUseDefaultConfigPathWhenVmHasNoConfig() {
        final Document document = XMLTools.getXMLDocument("<vm name='bare'/>");

        vmParser.parseVM(document.getDocumentElement(), host, namesToConfigs);

        assertThat(namesToConfigs).containsEntry("bare", "/etc/libvirt/qemu/bare.xml");
        assertThat(vmParser.getRemotePort("bare")).isEqualTo(-1);
        assertThat(vmParser.getDomainNames()).doesNotContain("bare");
    }

    private String readFile(final String resourceName) {
        try {
            return Resources.toString(Resources.getResource(resourceName), Charsets.UTF_8);
        } catch (final IOException e) {
            throw new RuntimeException(e);
        }
    }
}
