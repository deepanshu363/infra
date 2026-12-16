import {
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP,
} from '../../../redux/slices/configuration';
import { ConfigurationGroup, ConfigurationValue } from '../../../redux/slices/configuration/types';
import { MdCheck } from 'react-icons/md';
import { shallowEqual, useDispatch } from 'react-redux';
import { useAppSelector } from '../../../hooks/useSelector';

type SelectGroupsItemProps = {
  group: ConfigurationGroup;
  value: ConfigurationValue;
};

export const SelectGroupsItem = ({ group, value }: SelectGroupsItemProps) => {
  const dispatch = useDispatch();
  // Although counter-intuitive, it is necessary to re-select
  // the value, to guarantee a re-render after an update
  const _value = useAppSelector(
    state => state.buildConfiguration.values.find(v => v.Key === value.Key),
    shallowEqual,
  );
  if (!_value) {
    return null;
  }
  const selected = _value.Groups.indexOf(group.Name) > -1;
  return (
    <li
      aria-label={group.Name}
      className={
        selected ? 'border-bottom border-gray text-primary' : 'border-bottom border-gray text-body'
      }
      style={{
        justifyContent: 'space-between',
        display: 'flex',
        padding: '10px 20px',
      }}
      key={group.Name}
      onClick={() => {
        const payload = { Key: _value.Key, Group: group.Name, CloseModal: false };
        if (selected) {
          dispatch(REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP(payload));
        } else {
          dispatch(ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP(payload));
        }
      }}
    >
      {group.Name}
      <MdCheck />
    </li>
  );
};
