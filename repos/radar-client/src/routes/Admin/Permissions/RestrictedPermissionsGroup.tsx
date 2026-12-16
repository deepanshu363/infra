import { Message } from '../../Common/Message';
import { useAppSelector } from '../../../hooks/useSelector';

export const RestrictedPermissionsGroup = () => {
  const name = useAppSelector(state => state.permissions.form.name);
  return (
    <Message variant="warning">
      Group <code>{name}</code> is restricted and may not be edited.
    </Message>
  );
};
