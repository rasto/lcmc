package lcmc.vm.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.inject.Provider;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.google.common.base.Charsets;
import com.google.common.io.Resources;

import lcmc.cluster.infrastructure.ssh.ExecCommandConfig;
import lcmc.cluster.infrastructure.ssh.Ssh;
import lcmc.cluster.infrastructure.ssh.SshOutput;
import lcmc.common.domain.ConvertCmdCallback;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.XMLTools;
import lcmc.host.domain.Host;
import lcmc.host.domain.parser.HostParser;
import lcmc.vm.domain.data.DiskData;
import lcmc.vm.domain.data.FilesystemData;
import lcmc.vm.domain.data.GraphicsData;
import lcmc.vm.domain.data.InputDevData;
import lcmc.vm.domain.data.InterfaceData;
import lcmc.vm.domain.data.ParallelData;
import lcmc.vm.domain.data.SerialData;
import lcmc.vm.domain.data.SoundData;
import lcmc.vm.domain.data.VideoData;
import lombok.SneakyThrows;

@ExtendWith(MockitoExtension.class)
class VmsXmlDocumentTest {

    private static final String DEFINE_COMMAND = "virsh define";
    private static final String VMS_XML = readFile("lcmc/vm/domain/vms.xml");

    @Spy
    private NetworkParser networkParser = new NetworkParser();
    @Spy
    private VMParser vmParser = new VMParser();
    @Mock
    private Provider<VMCreator> vmCreatorProvider;
    @InjectMocks
    private VmsXml vmsXml;
    @Mock
    private Host host;
    @Mock
    private HostParser hostParser;
    @Mock
    private Ssh ssh;

    @Test
    void shouldParseXmlAndRememberChecksum() {
        parseVmsXml();

        verify(host).setVMInfoMD5("md5-1");
        verify(hostParser).setLibvirtVersion("1.2.3");
        assertThat(vmsXml.getConfig()).isEqualTo(VMS_XML);
        assertThat(vmsXml.getDefinedOnHost()).isSameAs(host);
    }

    @Test
    void shouldExposeParsedDomains() {
        parseVmsXml();

        assertThat(vmsXml.getDomainNames()).containsExactly("dom1", "dom2");
        assertThat(vmsXml.isRunning("dom1")).isTrue();
        assertThat(vmsXml.isSuspended("dom2")).isTrue();
        assertThat(vmsXml.getRemotePort("dom2")).isEqualTo(5902);
        assertThat(vmsXml.getValue("dom1", VMParams.VM_PARAM_VCPU)).isEqualTo("2");
        assertThat(vmsXml.getNameFromConfig("/etc/xen/vm/dom2.xml")).isEqualTo("dom2");
        assertThat(vmsXml.getConfigs()).hasSize(2);
        assertThat(vmsXml.getNetworks()).containsExactly(new StringValue("default"));
        assertThat(vmsXml.getUsedMacAddresses()).hasSize(2);
        assertThat(vmsXml.getSourceFileDirs()).containsExactly("/var/lib/libvirt/images/");
    }

    @Test
    void shouldExposeParsedDevices() {
        parseVmsXml();

        assertThat(vmsXml.getDisks("dom1")).containsOnlyKeys("vda", "hdc");
        assertThat(vmsXml.getFilesystems("dom1")).containsOnlyKeys("/mnt/share");
        assertThat(vmsXml.getInterfaces("dom1")).containsOnlyKeys("52:54:00:aa:bb:cc", "52:54:00:dd:ee:ff");
        assertThat(vmsXml.getInputDevs("dom1")).containsOnlyKeys("tablet : usb", "mouse : ps2");
        assertThat(vmsXml.getGraphicDisplays("dom1")).containsOnlyKeys("vnc : 5905", "sdl (:0.0)");
        assertThat(vmsXml.getSounds("dom1")).containsOnlyKeys("ac97");
        assertThat(vmsXml.getSerials("dom1")).containsOnlyKeys("serial 0 / tcp");
        assertThat(vmsXml.getParallels("dom1")).containsOnlyKeys("parallel 1 / tcp");
        assertThat(vmsXml.getVideos("dom1")).containsOnlyKeys("cirrus");
    }

    @Test
    void shouldNotReparseWhenChecksumIsUnchanged() {
        vmsXml.init(host);
        given(host.getVMInfoMD5()).willReturn("md5-1");

        assertThat(vmsXml.parseXml(VMS_XML)).isFalse();

        assertThat(vmsXml.getDomainNames()).isEmpty();
        verify(host, never()).setVMInfoMD5(anyString());
    }

    @Test
    void shouldNotParseEmptyXml() {
        vmsXml.init(host);

        assertThat(vmsXml.parseXml("")).isFalse();

        assertThat(vmsXml.getConfig()).isEmpty();
        assertThat(vmsXml.getDomainNames()).isEmpty();
    }

    @Test
    void shouldNotParseXmlWithoutChecksum() {
        vmsXml.init(host);

        assertThat(vmsXml.parseXml("<vms><vm name='dom1'/></vms>")).isFalse();

        assertThat(vmsXml.getDomainNames()).isEmpty();
    }

    @Test
    void shouldFetchAndParseXmlFromHost() {
        vmsXml.init(host);
        given(host.getHostParser()).willReturn(hostParser);
        given(hostParser.getDistCommand(eq("VMSXML.GetData"), (ConvertCmdCallback) isNull())).willReturn("get-data");
        given(host.captureCommand(any(ExecCommandConfig.class))).willReturn(new SshOutput(VMS_XML, 0));
        given(host.getName()).willReturn("host1");

        assertThat(vmsXml.parseXml()).isTrue();

        final ArgumentCaptor<ExecCommandConfig> config = ArgumentCaptor.forClass(ExecCommandConfig.class);
        verify(host).captureCommand(config.capture());
        given(hostParser.replaceVars(anyString())).willAnswer(invocation -> invocation.getArgument(0));
        assertThat(config.getValue().host(host).getCommand()).isEqualTo("get-data");
        assertThat(vmsXml.getDomainNames()).containsExactly("dom1", "dom2");
    }

    @Test
    void shouldNotParseWhenFetchingXmlFails() {
        vmsXml.init(host);
        given(host.getHostParser()).willReturn(hostParser);
        given(hostParser.getDistCommand(eq("VMSXML.GetData"), (ConvertCmdCallback) isNull())).willReturn("get-data");
        given(host.captureCommand(any(ExecCommandConfig.class))).willReturn(new SshOutput(VMS_XML, 1));

        assertThat(vmsXml.parseXml()).isFalse();

        assertThat(vmsXml.getConfig()).isNull();
    }

    @Test
    void shouldNotParseWhenHostReturnsNoOutput() {
        vmsXml.init(host);
        given(host.getHostParser()).willReturn(hostParser);
        given(hostParser.getDistCommand(eq("VMSXML.GetData"), (ConvertCmdCallback) isNull())).willReturn("get-data");
        given(host.captureCommand(any(ExecCommandConfig.class))).willReturn(new SshOutput(null, 0));

        assertThat(vmsXml.parseXml()).isFalse();
    }

    @Test
    void shouldFindDomainNode() {
        parseVmsXml();

        final Node domainNode = vmsXml.getDomainNode("dom1");

        assertThat(domainNode.getNodeName()).isEqualTo("domain");
        assertThat(XMLTools.getText(XMLTools.getChildNode(domainNode, "name"))).isEqualTo("dom1");
        assertThat(vmsXml.getDomainNode("unknown")).isNull();
    }

    @Test
    void shouldCreateDomainXmlWithVmCreator() {
        vmsXml.init(host);
        given(vmCreatorProvider.get()).willReturn(new VMCreator());

        final Node domainNode = vmsXml.createDomainXML("uuid-9", "dom9", domainParameters("xen"), false);

        assertThat(XMLTools.getAttribute(domainNode, "type")).isEqualTo("xen");
        assertThat(XMLTools.getText(XMLTools.getChildNode(domainNode, "uuid"))).isEqualTo("uuid-9");
        assertThat(XMLTools.getText(XMLTools.getChildNode(domainNode, "name"))).isEqualTo("dom9");
    }

    @Test
    void shouldSaveCreatedDomainToConfigOfItsType() {
        vmsXml.init(host);
        given(vmCreatorProvider.get()).willReturn(new VMCreator());
        stubSave();
        final Node domainNode = vmsXml.createDomainXML("uuid-9", "dom9", domainParameters("lxc"), false);

        vmsXml.saveAndDefine(domainNode, "dom9", "--connect lxc:///");

        @SuppressWarnings("unchecked")
        final ArgumentCaptor<Map<String, String>> replaceHash = ArgumentCaptor.forClass((Class) Map.class);
        verify(host).getDistCommand(eq("VIRSH.Define"), replaceHash.capture());
        assertThat(replaceHash.getValue()).containsEntry("@CONFIG@",
                                                         "/etc/libvirt/lxc/dom9.xml.new && rm /etc/libvirt/lxc/dom9.xml.new")
                                          .containsEntry("@OPTIONS@", "--connect lxc:///");
        verify(ssh).scp(contains("<name>dom9</name>"), eq("/etc/libvirt/lxc/dom9.xml"), eq("0600"), eq(true),
                        eq(DEFINE_COMMAND), isNull(), isNull());
        verify(host).setVMInfoMD5(null);
    }

    @Test
    void shouldNotModifyUnknownDomain() {
        parseVmsXml();

        assertThat(vmsXml.modifyDomainXML("unknown", domainParameters("kvm"))).isNull();
    }

    @Test
    void shouldModifyDomainXml() {
        parseVmsXml();
        given(vmCreatorProvider.get()).willReturn(new VMCreator());
        final Map<String, String> parameters = domainParameters("kvm");
        parameters.put(VMParams.VM_PARAM_VCPU, "8");

        final Node domainNode = vmsXml.modifyDomainXML("dom1", parameters);

        assertThat(domainNode).isSameAs(vmsXml.getDomainNode("dom1"));
        assertThat(text(domainNode, "vcpu")).isEqualTo("8");
    }

    @Test
    void shouldModifyExistingDisk() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(DiskData.SAVED_TARGET_DEVICE, "vda");
        parameters.put(DiskData.SOURCE_FILE, "/var/lib/libvirt/images/new.img");
        parameters.put(DiskData.DRIVER_CACHE, "writeback");
        parameters.put(DiskData.SHAREABLE, null);

        vmsXml.modifyDiskXML(domainNode, "dom1", parameters);

        assertThat(nodes(domainNode, "devices/disk").getLength()).isEqualTo(2);
        final Element disk = element(domainNode, "devices/disk[target/@dev='vda']");
        assertThat(element(disk, "source").getAttribute("file")).isEqualTo("/var/lib/libvirt/images/new.img");
        assertThat(element(disk, "driver").getAttribute("cache")).isEqualTo("writeback");
        assertThat(element(disk, "driver").getAttribute("name")).isEqualTo("qemu");
        assertThat(nodes(disk, "shareable").getLength()).isZero();
        assertThat(nodes(disk, "address").getLength()).isZero();
    }

    @Test
    void shouldAddNewDisk() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(DiskData.TYPE, "file");
        parameters.put(DiskData.TARGET_DEVICE, "vdb");
        parameters.put(DiskData.TARGET_BUS, "virtio");
        parameters.put(DiskData.TARGET_TYPE, "disk");
        parameters.put(DiskData.SOURCE_FILE, "/b.img");
        parameters.put(DiskData.READONLY, "True");
        parameters.put(DiskData.SHAREABLE, null);

        vmsXml.modifyDiskXML(domainNode, "dom1", parameters);

        assertThat(nodes(domainNode, "devices/disk").getLength()).isEqualTo(3);
        final Element disk = element(domainNode, "devices/disk[target/@dev='vdb']");
        assertThat(disk.getAttribute("type")).isEqualTo("file");
        assertThat(disk.getAttribute("device")).isEqualTo("disk");
        assertThat(element(disk, "target").getAttribute("bus")).isEqualTo("virtio");
        assertThat(element(disk, "source").getAttribute("file")).isEqualTo("/b.img");
        assertThat(nodes(disk, "readonly").getLength()).isEqualTo(1);
        assertThat(nodes(disk, "shareable").getLength()).isZero();
    }

    @Test
    void shouldUpdateSourceHostsOfNetworkDisk() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(DiskData.SAVED_TARGET_DEVICE, "hdc");
        parameters.put(DiskData.SOURCE_NAME, "pool/image2");
        parameters.put(DiskData.SOURCE_HOST_NAME, "mon1, mon3");
        parameters.put(DiskData.SOURCE_HOST_PORT, "6789,6791");
        parameters.put(DiskData.AUTH_USERNAME, "libvirt");
        parameters.put(DiskData.AUTH_SECRET_UUID, "uuid-2");

        vmsXml.modifyDiskXML(domainNode, "dom1", parameters);

        final Element disk = element(domainNode, "devices/disk[target/@dev='hdc']");
        assertThat(element(disk, "source").getAttribute("name")).isEqualTo("pool/image2");
        final NodeList hosts = nodes(disk, "source/host");
        assertThat(hosts.getLength()).isEqualTo(2);
        assertThat(((Element) hosts.item(0)).getAttribute("name")).isEqualTo("mon1");
        assertThat(((Element) hosts.item(0)).getAttribute("port")).isEqualTo("6789");
        assertThat(((Element) hosts.item(1)).getAttribute("name")).isEqualTo("mon3");
        assertThat(((Element) hosts.item(1)).getAttribute("port")).isEqualTo("6791");
        assertThat(element(disk, "auth").getAttribute("username")).isEqualTo("libvirt");
        assertThat(element(disk, "auth/secret").getAttribute("uuid")).isEqualTo("uuid-2");
        assertThat(element(disk, "auth/secret").getAttribute("type")).isEqualTo("ceph");
    }

    @Test
    void shouldRemoveSurplusSourceHost() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(DiskData.SAVED_TARGET_DEVICE, "hdc");
        parameters.put(DiskData.SOURCE_NAME, "pool/image");
        parameters.put(DiskData.SOURCE_HOST_NAME, "mon9");
        parameters.put(DiskData.SOURCE_HOST_PORT, "7000");

        vmsXml.modifyDiskXML(domainNode, "dom1", parameters);

        final NodeList hosts = nodes(domainNode, "devices/disk[target/@dev='hdc']/source/host");
        assertThat(hosts.getLength()).isEqualTo(1);
        assertThat(((Element) hosts.item(0)).getAttribute("name")).isEqualTo("mon9");
        assertThat(((Element) hosts.item(0)).getAttribute("port")).isEqualTo("7000");
    }

    @Test
    void shouldNotModifyDeviceOfUnknownDomain() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(DiskData.TARGET_DEVICE, "vdz");

        vmsXml.modifyDiskXML(domainNode, "unknown", parameters);
        vmsXml.modifyDiskXML(null, "dom1", parameters);

        assertThat(nodes(domainNode, "devices/disk").getLength()).isEqualTo(2);
    }

    @Test
    void shouldNotModifyDeviceOfDomainWithoutDevices() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        domainNode.removeChild(XMLTools.getChildNode(domainNode, "devices"));
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(DiskData.TARGET_DEVICE, "vdz");

        vmsXml.modifyDiskXML(domainNode, "dom1", parameters);

        assertThat(nodes(domainNode, "//disk").getLength()).isZero();
    }

    @Test
    void shouldModifyInterfaceFoundByMacAddress() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(InterfaceData.SAVED_MAC_ADDRESS, "52:54:00:aa:bb:cc");
        parameters.put(InterfaceData.SOURCE_BRIDGE, "br1");
        parameters.put(InterfaceData.TARGET_DEV, null);
        parameters.put(InterfaceData.MODEL_TYPE, "e1000");

        vmsXml.modifyInterfaceXML(domainNode, "dom1", parameters);

        assertThat(nodes(domainNode, "devices/interface").getLength()).isEqualTo(2);
        final Element iface = element(domainNode, "devices/interface[mac/@address='52:54:00:aa:bb:cc']");
        assertThat(element(iface, "source").getAttribute("bridge")).isEqualTo("br1");
        assertThat(element(iface, "target").hasAttribute("dev")).isFalse();
        assertThat(element(iface, "model").getAttribute("type")).isEqualTo("e1000");
        assertThat(nodes(iface, "address").getLength()).isZero();
    }

    @Test
    void shouldModifyFilesystemFoundByTargetDir() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(FilesystemData.SAVED_TARGET_DIR, "/mnt/share");
        parameters.put(FilesystemData.SOURCE_DIR, "/srv/other");

        vmsXml.modifyFilesystemXML(domainNode, "dom1", parameters);

        assertThat(nodes(domainNode, "devices/filesystem").getLength()).isEqualTo(1);
        assertThat(element(domainNode, "devices/filesystem/source").getAttribute("dir")).isEqualTo("/srv/other");
    }

    @Test
    void shouldModifyInputDeviceFoundByTypeAndBus() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(InputDevData.SAVED_TYPE, "mouse");
        parameters.put(InputDevData.SAVED_BUS, "ps2");
        parameters.put(InputDevData.BUS, "usb");

        vmsXml.modifyInputDevXML(domainNode, "dom1", parameters);

        assertThat(nodes(domainNode, "devices/input").getLength()).isEqualTo(2);
        assertThat(element(domainNode, "devices/input[@type='mouse']").getAttribute("bus")).isEqualTo("usb");
    }

    @Test
    void shouldAddGraphicsDevice() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(GraphicsData.TYPE, "spice");
        parameters.put(GraphicsData.PORT, "-1");
        parameters.put(GraphicsData.AUTOPORT, "yes");
        parameters.put(GraphicsData.PASSWD, "");

        vmsXml.modifyGraphicsXML(domainNode, "dom1", parameters);

        assertThat(nodes(domainNode, "devices/graphics").getLength()).isEqualTo(3);
        final Element graphics = element(domainNode, "devices/graphics[@type='spice']");
        assertThat(graphics.getAttribute("port")).isEqualTo("-1");
        assertThat(graphics.getAttribute("autoport")).isEqualTo("yes");
        assertThat(graphics.hasAttribute("passwd")).isFalse();
    }

    @Test
    void shouldModifyGraphicsDeviceFoundByType() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(GraphicsData.SAVED_TYPE, "vnc");
        parameters.put(GraphicsData.LISTEN, "127.0.0.1");
        parameters.put(GraphicsData.PASSWD, "");

        vmsXml.modifyGraphicsXML(domainNode, "dom1", parameters);

        final Element graphics = element(domainNode, "devices/graphics[@type='vnc']");
        assertThat(graphics.getAttribute("listen")).isEqualTo("127.0.0.1");
        assertThat(graphics.hasAttribute("passwd")).isFalse();
        assertThat(graphics.getAttribute("keymap")).isEqualTo("en-us");
    }

    @Test
    void shouldModifySoundFoundByModel() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(SoundData.SAVED_MODEL, "ac97");
        parameters.put(SoundData.MODEL, "es1370");

        vmsXml.modifySoundXML(domainNode, "dom1", parameters);

        assertThat(nodes(domainNode, "devices/sound").getLength()).isEqualTo(1);
        final Element sound = element(domainNode, "devices/sound");
        assertThat(sound.getAttribute("model")).isEqualTo("es1370");
        assertThat(nodes(sound, "address").getLength()).isZero();
    }

    @Test
    void shouldModifySerialFoundByType() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(SerialData.SAVED_TYPE, "tcp");
        parameters.put(SerialData.BIND_SOURCE_SERVICE, "5000");
        parameters.put(SerialData.PROTOCOL_TYPE, "raw");

        vmsXml.modifySerialXML(domainNode, "dom1", parameters);

        assertThat(nodes(domainNode, "devices/serial").getLength()).isEqualTo(1);
        assertThat(element(domainNode, "devices/serial/source").getAttribute("service")).isEqualTo("5000");
        assertThat(element(domainNode, "devices/serial/protocol").getAttribute("type")).isEqualTo("raw");
    }

    @Test
    void shouldAddParallelWhenTypeDoesNotMatch() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(ParallelData.SAVED_TYPE, "pty");
        parameters.put(ParallelData.TYPE, "pty");
        parameters.put(ParallelData.TARGET_PORT, "0");

        vmsXml.modifyParallelXML(domainNode, "dom1", parameters);

        assertThat(nodes(domainNode, "devices/parallel").getLength()).isEqualTo(2);
        assertThat(element(domainNode, "devices/parallel[@type='pty']/target").getAttribute("port")).isEqualTo("0");
    }

    @Test
    void shouldModifyVideoFoundByModelType() {
        parseVmsXml();
        final Node domainNode = vmsXml.getDomainNode("dom1");
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(VideoData.SAVED_MODEL_TYPE, "cirrus");
        parameters.put(VideoData.MODEL_TYPE, "vga");
        parameters.put(VideoData.MODEL_VRAM, "16384");

        vmsXml.modifyVideoXML(domainNode, "dom1", parameters);

        assertThat(nodes(domainNode, "devices/video").getLength()).isEqualTo(1);
        final Element model = element(domainNode, "devices/video/model");
        assertThat(model.getAttribute("type")).isEqualTo("vga");
        assertThat(model.getAttribute("vram")).isEqualTo("16384");
        assertThat(model.getAttribute("heads")).isEqualTo("1");
    }

    @Test
    void shouldRemoveDiskAndSaveDomain() {
        parseVmsXml();
        stubSave();
        final Map<String, String> parameters = Map.of(DiskData.SAVED_TARGET_DEVICE, "hdc");

        vmsXml.removeDiskXML("dom1", parameters, "--opts");

        final Node domainNode = vmsXml.getDomainNode("dom1");
        assertThat(nodes(domainNode, "devices/disk").getLength()).isEqualTo(1);
        assertThat(element(domainNode, "devices/disk/target").getAttribute("dev")).isEqualTo("vda");
        verify(ssh).scp(anyString(), eq("/etc/libvirt/qemu/dom1.xml"), eq("0600"), eq(true), eq(DEFINE_COMMAND),
                        isNull(), isNull());
    }

    @Test
    void shouldRemoveEachDeviceType() {
        parseVmsXml();
        stubSave();

        vmsXml.removeFilesystemXML("dom1", Map.of(FilesystemData.SAVED_TARGET_DIR, "/mnt/share"), "");
        vmsXml.removeInterfaceXML("dom1", Map.of(InterfaceData.SAVED_MAC_ADDRESS, "52:54:00:dd:ee:ff"), "");
        vmsXml.removeInputDevXML("dom1", Map.of(InputDevData.SAVED_TYPE, "mouse", InputDevData.SAVED_BUS, "ps2"), "");
        vmsXml.removeGraphicsXML("dom1", Map.of(GraphicsData.SAVED_TYPE, "sdl"), "");
        vmsXml.removeSoundXML("dom1", Map.of(SoundData.SAVED_MODEL, "ac97"), "");
        vmsXml.removeSerialXML("dom1", Map.of(SerialData.SAVED_TYPE, "tcp"), "");
        vmsXml.removeParallelXML("dom1", Map.of(ParallelData.SAVED_TYPE, "tcp"), "");
        vmsXml.removeVideoXML("dom1", Map.of(VideoData.SAVED_MODEL_TYPE, "cirrus"), "");

        final Node domainNode = vmsXml.getDomainNode("dom1");
        assertThat(nodes(domainNode, "devices/filesystem").getLength()).isZero();
        assertThat(nodes(domainNode, "devices/interface").getLength()).isEqualTo(1);
        assertThat(nodes(domainNode, "devices/input").getLength()).isEqualTo(1);
        assertThat(element(domainNode, "devices/input").getAttribute("type")).isEqualTo("tablet");
        assertThat(nodes(domainNode, "devices/graphics").getLength()).isEqualTo(1);
        assertThat(element(domainNode, "devices/graphics").getAttribute("type")).isEqualTo("vnc");
        assertThat(nodes(domainNode, "devices/sound").getLength()).isZero();
        assertThat(nodes(domainNode, "devices/serial").getLength()).isZero();
        assertThat(nodes(domainNode, "devices/parallel").getLength()).isZero();
        assertThat(nodes(domainNode, "devices/video").getLength()).isZero();
    }

    @Test
    void shouldKeepDevicesWhenNothingMatches() {
        parseVmsXml();
        stubSave();

        vmsXml.removeDiskXML("dom1", Map.of(DiskData.SAVED_TARGET_DEVICE, "sdz"), "");
        vmsXml.removeInterfaceXML("dom1", Map.of(), "");

        final Node domainNode = vmsXml.getDomainNode("dom1");
        assertThat(nodes(domainNode, "devices/disk").getLength()).isEqualTo(2);
        assertThat(nodes(domainNode, "devices/interface").getLength()).isEqualTo(2);
    }

    @Test
    void shouldNotRemoveDeviceOfUnknownDomain() {
        parseVmsXml();

        vmsXml.removeDiskXML("unknown", Map.of(DiskData.SAVED_TARGET_DEVICE, "vda"), "");

        verify(ssh, never()).scp(anyString(), anyString(), anyString(), anyBoolean(), anyString(), any(), any());
    }

    private void parseVmsXml() {
        vmsXml.init(host);
        given(host.getHostParser()).willReturn(hostParser);
        given(host.getName()).willReturn("host1");
        assertThat(vmsXml.parseXml(VMS_XML)).isTrue();
    }

    private void stubSave() {
        given(host.getDistCommand(eq("VIRSH.Define"), anyMap())).willReturn(DEFINE_COMMAND);
        given(host.getSSH()).willReturn(ssh);
    }

    private Map<String, String> domainParameters(final String domainType) {
        final Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(VMParams.VM_PARAM_DOMAIN_TYPE, domainType);
        parameters.put(VMParams.VM_PARAM_MEMORY, "524288");
        parameters.put(VMParams.VM_PARAM_CURRENTMEMORY, "524288");
        parameters.put(VMParams.VM_PARAM_VCPU, "1");
        parameters.put(VMParams.VM_PARAM_TYPE, "hvm");
        parameters.put(VMParams.VM_PARAM_TYPE_ARCH, "x86_64");
        parameters.put(VMParams.VM_PARAM_TYPE_MACHINE, "pc");
        parameters.put(VMParams.VM_PARAM_BOOT, "hd");
        parameters.put(VMParams.VM_PARAM_CLOCK_OFFSET, "utc");
        parameters.put(VMParams.VM_PARAM_CPU_MATCH, "");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_TOPOLOGY_SOCKETS, "");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_TOPOLOGY_CORES, "");
        parameters.put(VMParams.VM_PARAM_CPUMATCH_TOPOLOGY_THREADS, "");
        parameters.put(VMParams.VM_PARAM_EMULATOR, "/usr/bin/kvm");
        return parameters;
    }

    private String text(final Node node, final String path) {
        return XMLTools.getText(nodes(node, path).item(0));
    }

    private Element element(final Node node, final String path) {
        return (Element) nodes(node, path).item(0);
    }

    @SneakyThrows
    private NodeList nodes(final Node node, final String path) {
        return (NodeList) XPathFactory.newInstance().newXPath().evaluate(path, node, XPathConstants.NODESET);
    }

    private static String readFile(final String resourceName) {
        try {
            return Resources.toString(Resources.getResource(resourceName), Charsets.UTF_8);
        } catch (final IOException e) {
            throw new RuntimeException(e);
        }
    }
}
