import { Button } from 'react-bootstrap';
import { MdAddCircle, MdModeEdit } from 'react-icons/md';
import { PermissionMode } from '../../../../redux/slices/permissions/types';
import { TOGGLE_PERMISSIONS_MODE } from '../../../../redux/slices/permissions';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

type ToggleProps = {
  type: PermissionMode;
};

export const Toggle = ({ type }: ToggleProps) => {
  const dispatch = useDispatch();
  const current = useAppSelector(state => state.permissions.mode);
  const icons = {
    Add: <MdAddCircle />,
    Edit: <MdModeEdit />,
  };
  return (
    <Button
      variant="secondary"
      style={{
        margin: 0,
        ...(type === 'Add'
          ? { borderTopRightRadius: 0, borderBottomRightRadius: 0 }
          : { borderTopLeftRadius: 0, borderBottomLeftRadius: 0 }),
      }}
      onClick={() => dispatch(TOGGLE_PERMISSIONS_MODE())}
      disabled={current === type}
    >
      {icons[type]} <span className="hidden-xs hidden-sm">{type}</span>
    </Button>
  );
};
