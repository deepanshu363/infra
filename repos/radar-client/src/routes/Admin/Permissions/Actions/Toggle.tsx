import { Button } from 'react-bootstrap';
import { MdDomain, MdPerson } from 'react-icons/md';
import { PermissionGroupType } from '../../../../redux/slices/permissions/types';
import { TOGGLE_PERMISSIONS_GROUP_TYPE } from '../../../../redux/slices/permissions';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

type ToggleProps = {
  type: PermissionGroupType;
};

export const Toggle = ({ type }: ToggleProps) => {
  const dispatch = useDispatch();
  const current = useAppSelector(state => state.permissions.type);
  const icons = {
    User: <MdPerson />,
    Product: <MdDomain />,
  };
  return (
    <Button
      variant="secondary"
      style={{
        margin: 0,
        ...(type === 'User'
          ? { borderTopRightRadius: 0, borderBottomRightRadius: 0 }
          : { borderTopLeftRadius: 0, borderBottomLeftRadius: 0 }),
      }}
      onClick={() => dispatch(TOGGLE_PERMISSIONS_GROUP_TYPE())}
      disabled={current === type}
    >
      {icons[type]} <span className="hidden-sm">{type} groups</span>
    </Button>
  );
};
