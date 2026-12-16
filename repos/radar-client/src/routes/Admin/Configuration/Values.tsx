import { ConfigurationValue } from '../../../redux/slices/configuration/types';
import { Create } from './Actions/Value/Create';
import { CREATE_BUILD_CONFIGURATION_VALUE_API } from '../../../redux/epics/configuration/createBuildConfigurationValueEpic';
import { Delete } from './Actions/Value/Delete';
import { DELETE_BUILD_CONFIGURATION_VALUE_API } from '../../../redux/epics/configuration/deleteBuildConfigurationValueEpic';
import { EditGroups } from './Actions/Value/EditGroups';
import { FETCH_BUILD_CONFIGURATION } from '../../../redux/slices/configuration';
import { IfAllowed } from '../../Auth/IfAllowed';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL } from '../../../redux/slices/modals';
import { Toggles } from './Actions/Toggles';
import { UPDATE_BUILD_CONFIGURATION_VALUE_API } from '../../../redux/epics/configuration/updateBuildConfigurationValueEpic';
import { usePermission } from '../../../hooks/usePermissions';
import { WIDTH } from '../../../styles/sizes';

export const Values = () => {
  const action = usePermission(UPDATE_BUILD_CONFIGURATION_VALUE_API)
    ? (value: ConfigurationValue) => SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL(value)
    : undefined;
  const unless = !usePermission(DELETE_BUILD_CONFIGURATION_VALUE_API);
  return (
    <>
      <NoPermission
        item="configuration values"
        apis={[
          CREATE_BUILD_CONFIGURATION_VALUE_API,
          UPDATE_BUILD_CONFIGURATION_VALUE_API,
          DELETE_BUILD_CONFIGURATION_VALUE_API,
        ]}
        style={{ margin: 15, marginBottom: 0 }}
      />
      <MemoryTable<ConfigurationValue>
        actions={[
          <Toggles />,
          <IfAllowed api={CREATE_BUILD_CONFIGURATION_VALUE_API}>
            <Create />
          </IfAllowed>,
        ]}
        columns={builder =>
          builder
            .STRING({ field: 'Key', action })
            .STRING({
              field: 'Value',
              style: { minWidth: WIDTH.narrow, wordBreak: 'break-all' },
              action,
            })
            .STRING({
              field: 'Description',
              style: { minWidth: WIDTH.narrow, wordBreak: 'break-word' },
              action,
            })
            .STRING({
              field: 'Groups',
              map: value => value.Groups.join(' '),
              render: value => <EditGroups value={value} />,
            })
            .VIRTUAL({
              render: value => <Delete value={value} />,
              unless,
            })
        }
        fetch={FETCH_BUILD_CONFIGURATION()}
        help={true}
        id="configuration values"
        selectors={{
          data: state => state.buildConfiguration.values,
          error: state => state.buildConfiguration.fetchingValuesErrorResponse,
          fetching: state => state.buildConfiguration.fetchingValues,
        }}
      />
    </>
  );
};
