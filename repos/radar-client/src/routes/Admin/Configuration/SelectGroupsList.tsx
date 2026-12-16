import { arrayEqualByProp } from '../../../utilities/comparators';
import { EditBuildConfigurationValueGroupsModalProps } from '../../Modals/EditBuildConfigurationValueGroupsModal';
import { Message } from '../../Common/Message';
import { SelectGroupsItem } from './SelectGroupsItem';
import { ShowIf } from '../../Utility/Show';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithLoading } from '../../Utility/WithLoading';

export const SelectGroupsList = ({ value }: EditBuildConfigurationValueGroupsModalProps) => {
  const groups = useAppSelector(state => state.buildConfiguration.groups, arrayEqualByProp('Name'));
  return (
    <WithLoading
      what="groups"
      selector={state =>
        state.buildConfiguration.fetchingGroups || state.buildConfiguration.managing
      }
      error={state => state.buildConfiguration.fetchingGroupsErrorResponse}
    >
      <ShowIf value={state => state.buildConfiguration.groups.length > 0}>
        <ul style={{ listStyleType: 'none', margin: 0, padding: 0, cursor: 'pointer' }}>
          {groups.map(group => (
            <SelectGroupsItem key={group.Name} value={value} group={group} />
          ))}
        </ul>
      </ShowIf>
      <ShowIf value={state => state.buildConfiguration.groups.length == 0}>
        <Message variant="info" style={{ margin: 0 }}>
          There are no configuration groups to display.
        </Message>
      </ShowIf>
    </WithLoading>
  );
};
