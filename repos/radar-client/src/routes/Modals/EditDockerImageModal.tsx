import startCase from 'lodash/startCase';
import { CREATE_DOCKER_IMAGE, UPDATE_DOCKER_IMAGE } from '../../redux/slices/docker';
import { EditImageForm } from '../Docker/EditImageForm';
import { FormEventHandler } from 'react';
import { Modal } from '../Common/Modal/Modal';
import { SubmitDockerForm } from '../Docker/SubmitDockerForm';
import { useDispatch } from 'react-redux';
import { useAppSelector } from '../../hooks/useSelector';

/**
 * This is a modal to create or edit docker images
 *
 * @param props The component props
 * @param props.operation `'create'` or `'edit'`
 */
export const EditDockerImageModal = () => {
  const dispatch = useDispatch();
  const props = useAppSelector(state => state.modals.editDockerImage);
  if (!props) {
    return null;
  }
  const onSubmit: FormEventHandler<HTMLFormElement> = e => {
    e.preventDefault();
    if (props.operation === 'create') {
      dispatch(CREATE_DOCKER_IMAGE());
    } else {
      dispatch(UPDATE_DOCKER_IMAGE());
    }
  };
  return (
    <Modal
      disabled={state => state.docker.managing}
      title={startCase(props.operation) + ' docker image'}
      onSubmit={onSubmit}
      submit={<SubmitDockerForm operation={props.operation} />}
    >
      <EditImageForm operation={props.operation} />
    </Modal>
  );
};
