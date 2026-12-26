package lcmc.crm.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import lcmc.common.domain.Application;
import lcmc.common.domain.StringValue;

class ServiceTest {

    @Test
    void groupCrmIdWithPrefixIsStrippedToId() {
        final Service service = new Service(Application.PACEMAKER_GROUP_NAME);

        service.setCrmId("grp_web");

        assertThat(service.getCrmId()).isEqualTo("grp_web");
        assertThat(service.getId()).isEqualTo("web");
        assertThat(service.getValue("id")).isEqualTo(new StringValue("web"));
    }

    @Test
    void groupCrmIdEqualToPrefixGivesEmptyId() {
        final Service service = new Service(Application.PACEMAKER_GROUP_NAME);

        service.setCrmId("grp_");

        assertThat(service.getId()).isEmpty();
    }

    @Test
    void groupCrmIdWithoutPrefixIsUsedAsId() {
        final Service service = new Service(Application.PACEMAKER_GROUP_NAME);

        service.setCrmId("mygroup");

        assertThat(service.getId()).isEqualTo("mygroup");
    }

    @Test
    void cloneCrmIdPrefixIsStripped() {
        final Service service = new Service(Application.PM_CLONE_SET_NAME);

        service.setCrmId("cl_ping");
        assertThat(service.getId()).isEqualTo("ping");

        service.setCrmId("cl_");
        assertThat(service.getId()).isEmpty();

        service.setCrmId("other");
        assertThat(service.getId()).isEqualTo("other");
    }

    @Test
    void masterSlaveCrmIdPrefixIsStripped() {
        final Service service = new Service(Application.PM_MASTER_SLAVE_SET_NAME);

        service.setCrmId("ms_drbd");
        assertThat(service.getId()).isEqualTo("drbd");

        service.setCrmId("ms_");
        assertThat(service.getId()).isEmpty();

        service.setCrmId("drbd_ms");
        assertThat(service.getId()).isEqualTo("drbd_ms");
    }

    @Test
    void primitiveCrmIdWithResourcePrefixIsStripped() {
        final Service service = new Service("IPaddr2");

        service.setCrmId("res_IPaddr2_1");

        assertThat(service.getId()).isEqualTo("1");
    }

    @Test
    void primitiveCrmIdWithStonithPrefixIsStripped() {
        final Service service = new Service("external/ipmi");

        service.setCrmId("stonith_external/ipmi_node1");

        assertThat(service.getId()).isEqualTo("node1");
    }

    @Test
    void primitiveCrmIdWithoutKnownPrefixIsUsedAsId() {
        final Service service = new Service("IPaddr2");

        service.setCrmId("res_Filesystem_1");

        assertThat(service.getId()).isEqualTo("res_Filesystem_1");
    }

    @Test
    void crmIdFromIdAddsGroupClonesAndMasterSlavePrefixes() {
        assertThat(new Service(Application.PACEMAKER_GROUP_NAME).getCrmIdFromId("web")).isEqualTo("grp_web");
        assertThat(new Service(Application.PACEMAKER_GROUP_NAME).getCrmIdFromId("grp_web")).isEqualTo("grp_web");
        assertThat(new Service(Application.PM_CLONE_SET_NAME).getCrmIdFromId("ping")).isEqualTo("cl_ping");
        assertThat(new Service(Application.PM_CLONE_SET_NAME).getCrmIdFromId("cl_ping")).isEqualTo("cl_ping");
        assertThat(new Service(Application.PM_MASTER_SLAVE_SET_NAME).getCrmIdFromId("drbd")).isEqualTo("ms_drbd");
        assertThat(new Service(Application.PM_MASTER_SLAVE_SET_NAME).getCrmIdFromId("ms_drbd")).isEqualTo("ms_drbd");
    }

    @Test
    void crmIdFromIdAddsResourcePrefixForPrimitives() {
        final Service service = new Service("IPaddr2");

        assertThat(service.getCrmIdFromId("1")).isEqualTo("res_IPaddr2_1");
        assertThat(service.getCrmIdFromId("res_IPaddr2_1")).isEqualTo("res_IPaddr2_1");
        assertThat(service.getCrmIdFromId("stonith_IPaddr2_1")).isEqualTo("stonith_IPaddr2_1");
    }

    @Test
    void crmIdFromIdAddsStonithPrefixForStonithPrimitives() {
        final Service service = new Service("external/ssh");
        service.setStonith(true);

        assertThat(service.getCrmIdFromId("1")).isEqualTo("stonith_external/ssh_1");
    }

    @Test
    void setIdAndCrmIdDerivesCrmId() {
        final Service service = new Service("Filesystem");

        service.setIdAndCrmId("data");

        assertThat(service.getId()).isEqualTo("data");
        assertThat(service.getCrmId()).isEqualTo("res_Filesystem_data");
        assertThat(service.getValue("id")).isEqualTo(new StringValue("data"));
    }

    @Test
    void setIdDoesNotChangeCrmId() {
        final Service service = new Service("Filesystem");
        service.setCrmId("res_Filesystem_1");

        service.setId("2");

        assertThat(service.getId()).isEqualTo("2");
        assertThat(service.getCrmId()).isEqualTo("res_Filesystem_1");
    }

    @Test
    void freshServiceIsAvailable() {
        final Service service = new Service("Filesystem");

        assertThat(service.isAvailable()).isTrue();
        assertThat(service.isAvailableWithText()).isNull();
    }

    @Test
    void newServiceIsNotAvailable() {
        final Service service = new Service("Filesystem");
        service.setNew(true);

        assertThat(service.isAvailable()).isFalse();
        assertThat(service.isAvailableWithText()).isEqualTo("it is not applied yet");
    }

    @Test
    void modifyingStaysUnavailableUntilDoneModifying() {
        final Service service = new Service("Filesystem");

        service.setModified(true);
        assertThat(service.isAvailableWithText()).isEqualTo("it is being modified");

        service.setModified(false);
        assertThat(service.isAvailable()).isFalse();
        assertThat(service.isAvailableWithText()).isEqualTo("it is being modified");

        service.doneModifying();
        assertThat(service.isAvailable()).isTrue();
    }

    @Test
    void removingStaysRemovedUntilDoneRemoving() {
        final Service service = new Service("Filesystem");

        service.setRemoved(true);
        assertThat(service.isRemoved()).isTrue();
        assertThat(service.isAvailableWithText()).isEqualTo("it is being removed");

        service.setRemoved(false);
        assertThat(service.isRemoved()).isTrue();
        assertThat(service.isAvailableWithText()).isEqualTo("it is being removed");

        service.doneRemoving();
        assertThat(service.isRemoved()).isFalse();
        assertThat(service.isAvailable()).isTrue();
    }

    @Test
    void orphanedServiceIsNotAvailable() {
        final Service service = new Service("Filesystem");
        service.setOrphaned(true);

        assertThat(service.isOrphaned()).isTrue();
        assertThat(service.isAvailable()).isFalse();
        assertThat(service.isAvailableWithText()).isEqualTo("cannot do that to an orphan");
    }

    @Test
    void setAvailableClearsNewModifiedAndRemovedFlags() {
        final Service service = new Service("Filesystem");
        service.setNew(true);
        service.setModified(true);
        service.setRemoved(true);
        service.doneModifying();
        service.doneRemoving();

        service.setAvailable();

        assertThat(service.isNew()).isFalse();
        assertThat(service.isAvailable()).isTrue();
    }

    @Test
    void resourceClassAndMasterFlagAreStored() {
        final Service service = new Service("drbd");

        service.setResourceClass("ocf");
        service.setMaster(true);

        assertThat(service.getResourceClass()).isEqualTo("ocf");
        assertThat(service.isMaster()).isTrue();
    }
}
