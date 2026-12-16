import { Badge, Button } from 'react-bootstrap';
import { MdEdit } from 'react-icons/md';
import { useDispatch } from 'react-redux';
import { ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_API } from '../../../../../redux/epics/configuration/addBuildConfigurationValueToGroupEpic';
import { REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_API } from '../../../../../redux/epics/configuration/removeBuildConfigurationValueGroupEpics';
import { REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP } from '../../../../../redux/slices/configuration';
import {
  SHOW_CONFIRMATION_WITH_ACTION_MODAL,
  SHOW_EDIT_BUILD_CONFIGURATION_VALUE_GROUPS_MODAL,
} from '../../../../../redux/slices/modals';
import { IfAllowed, IfDisallowed } from '../../../../Auth/IfAllowed';
import { WithValueProps } from '../types';

export const EditGroups = ({ value }: WithValueProps) => {
  const dispatch = useDispatch();
  return (
    <div style={{ display: 'flex' }}>
      <IfAllowed api={ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_API}>
        <Button
          aria-label="edit groups"
          style={{ alignSelf: 'center', margin: '-5px 5px -5px -5px' }}
          variant="primary"
          size="sm"
          onClick={() => dispatch(SHOW_EDIT_BUILD_CONFIGURATION_VALUE_GROUPS_MODAL({ value }))}
        >
          <MdEdit />
        </Button>
      </IfAllowed>
      {value.Groups.length === 0 && <em>No groups found&hellip;</em>}
      <div style={{ display: 'flex', flexDirection: 'column' }}>
        {value.Groups.map(group => {
          return (
            <div key={group} style={{ marginBottom: 3 }}>
              <IfAllowed api={REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_API}>
                <Button
                  aria-label="remove group"
                  variant="secondary"
                  style={{ padding: '2px 4px', lineHeight: 1, fontSize: 14 }}
                  onClick={() =>
                    dispatch(
                      SHOW_CONFIRMATION_WITH_ACTION_MODAL({
                        action: () =>
                          dispatch(
                            REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP({
                              Key: value.Key,
                              Group: group,
                              CloseModal: true,
                            }),
                          ),
                        loading: state => state.buildConfiguration.managing,
                        message: (
                          <>
                            You are about to remove group <code>{group}</code> from value{' '}
                            <code>{value.Key}</code>
                          </>
                        ),
                        title: 'Remove build configuration group from value',
                      }),
                    )
                  }
                >
                  {group} | &times;
                </Button>
              </IfAllowed>
              <IfDisallowed api={REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_API}>
                <Badge>{group}</Badge>
              </IfDisallowed>
            </div>
          );
        })}
      </div>
    </div>
  );
};
