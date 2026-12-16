import { CREATE_JOB, UPDATE_JOB } from '../../redux/slices/jobs';
import { EditJobForm } from '../Product/Jobs/EditJobForm';
import { FormEventHandler } from 'react';
import { Modal } from '../Common/Modal/Modal';
import { SubmitJobForm } from '../Product/Jobs/SubmitJobForm';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import startCase from 'lodash/startCase';

/**
 * This is a modal to create or edit docker images
 *
 * @param props The component props
 * @param props.operation `'create'` or `'edit'`
 */
export const EditJobModal = () => {
  const dispatch = useDispatch();
  const props = useAppSelector(state => state.modals.editJob);
  if (!props) {
    return null;
  }
  const onSubmit: FormEventHandler<HTMLFormElement> = e => {
    e.preventDefault();
    if (props.operation === 'create') {
      dispatch(CREATE_JOB());
    } else {
      dispatch(UPDATE_JOB());
    }
  };
  return (
    <Modal
      disabled={state => state.launchpad.managing}
      title={startCase(props.operation) + ' job'}
      onSubmit={onSubmit}
      submit={<SubmitJobForm operation={props.operation} />}
      width={800}
    >
      <EditJobForm operation={props.operation} />
    </Modal>
  );
};
