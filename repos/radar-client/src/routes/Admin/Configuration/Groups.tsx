import { ConfigurationGroup } from '../../../redux/slices/configuration/types';
import { Create } from './Actions/Group/Create';
import { CREATE_BUILD_CONFIGURATION_GROUP_API } from '../../../redux/epics/configuration/createBuildConfigurationGroupEpic';
import { Delete } from './Actions/Group/Delete';
import { DELETE_BUILD_CONFIGURATION_GROUP_API } from '../../../redux/epics/configuration/deleteBuildConfigurationGroupEpic';
import { FETCH_BUILD_CONFIGURATION_GROUPS } from '../../../redux/slices/configuration';
import { IfAllowed } from '../../Auth/IfAllowed';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL } from '../../../redux/slices/modals';
import { Toggles } from './Actions/Toggles';
import { UPDATE_BUILD_CONFIGURATION_GROUP_API } from '../../../redux/epics/configuration/updateBuildConfigurationGroupEpic';
import { usePermission } from '../../../hooks/usePermissions';

export const Groups = () => {
  const action = usePermission(UPDATE_BUILD_CONFIGURATION_GROUP_API)
    ? (group: ConfigurationGroup) => SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL(group)
    : undefined;
  const unless = !usePermission(DELETE_BUILD_CONFIGURATION_GROUP_API);
  return (
    <>
      <NoPermission
        item="configuration groups"
        apis={[
          CREATE_BUILD_CONFIGURATION_GROUP_API,
          UPDATE_BUILD_CONFIGURATION_GROUP_API,
          DELETE_BUILD_CONFIGURATION_GROUP_API,
        ]}
        style={{ margin: 15, marginBottom: 0 }}
      />
      <MemoryTable<ConfigurationGroup>
        actions={[
          <Toggles />,
          <IfAllowed api={CREATE_BUILD_CONFIGURATION_GROUP_API}>
            <Create />
          </IfAllowed>,
        ]}
        columns={builder =>
          builder
            .STRING({ field: 'Name', action })
            .STRING({ field: 'Description', action })
            .VIRTUAL({
              render: group => <Delete group={group} />,
              unless,
            })
        }
        fetch={FETCH_BUILD_CONFIGURATION_GROUPS()}
        help={true}
        id="configuration groups"
        selectors={{
          data: state => state.buildConfiguration.groups,
          error: state => state.buildConfiguration.fetchingGroupsErrorResponse,
          fetching: state => state.buildConfiguration.fetchingGroups,
        }}
      />
    </>
  );
};
