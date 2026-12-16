import { ProxyForm } from '../../Common/Form/ProxyForm';
import { RestrictedPermissionsGroup } from './RestrictedPermissionsGroup';
import { SET_PERMISSION_GROUP_NAME } from '../../../redux/slices/permissions';
import { TextControl } from '../../Common/Form/TextControl';
import { useAppSelector } from '../../../hooks/useSelector';

export const EditPermissionGroupForm = () => {
  const restricted = useAppSelector(state => state.permissions.form.restricted);
  if (restricted) {
    return <RestrictedPermissionsGroup />;
  }
  return (
    <ProxyForm disabled={state => state.permissions.managing}>
      <TextControl
        autoFocus
        name="Name"
        selector={state => state.permissions.form.name}
        set={SET_PERMISSION_GROUP_NAME}
        maxLength={50}
        required
      />
    </ProxyForm>
  );
};
