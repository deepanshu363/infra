import startCase from 'lodash/startCase';
import {
  CREATE_PRODUCT_GROUP,
  CREATE_USER_GROUP,
  EDIT_PRODUCT_GROUP,
  EDIT_USER_GROUP,
} from '../../redux/slices/permissions';
import { EditPermissionGroupForm } from '../Admin/Permissions/EditPermissionGroupForm';
import { FormEventHandler } from 'react';
import { Modal } from '../Common/Modal/Modal';
import { SubmitPermissionGroupForm } from '../Admin/Permissions/SubmitPermissionGroupForm';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';

/**
 * This is a modal used to edit permission groups.
 */
export const EditPermissionGroupModal = () => {
  const dispatch = useDispatch();
  const type = useAppSelector(state => state.permissions.type);
  const props = useAppSelector(state => state.modals.editPermissionGroup);
  if (!props) {
    return null;
  }
  const onSubmit: FormEventHandler<HTMLFormElement> = e => {
    e.preventDefault();
    if (props.operation === 'create') {
      if (type === 'User') {
        dispatch(CREATE_USER_GROUP());
      } else {
        dispatch(CREATE_PRODUCT_GROUP());
      }
    } else {
      if (type === 'User') {
        dispatch(EDIT_USER_GROUP());
      } else {
        dispatch(EDIT_PRODUCT_GROUP());
      }
    }
  };

  return (
    <Modal
      disabled={state => state.permissions.managing}
      title={`${startCase(props.operation)} ${type.toLowerCase()} permission group`}
      onSubmit={onSubmit}
      submit={<SubmitPermissionGroupForm />}
    >
      <EditPermissionGroupForm />
    </Modal>
  );
};
