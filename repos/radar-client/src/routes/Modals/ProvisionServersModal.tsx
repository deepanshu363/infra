import { FormEventHandler } from 'react';
import { Modal } from '../Common/Modal/Modal';
import { PROVISION_SERVERS } from '../../redux/slices/servers';
import { ProvisionForm } from '../Admin/Servers/Forms/ProvisionForm';
import { SubmitProvisionForm } from '../Admin/Servers/Forms/SubmitProvisionForm';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';

/**
 * Modal to update the template for one or more product servers
 */
export const ProvisionServersModal = () => {
  const dispatch = useDispatch();
  const noun = useAppSelector(state =>
    state.servers.selectedServers.length > 1 ? 'servers' : 'server',
  );
  const props = useAppSelector(state => state.modals.provisionServers);
  if (!props) {
    return null;
  }
  const onSubmit: FormEventHandler<HTMLFormElement> = e => {
    e.preventDefault();
    dispatch(PROVISION_SERVERS());
  };
  return (
    <Modal
      title={'Provision ' + noun}
      submit={<SubmitProvisionForm />}
      onSubmit={onSubmit}
      disabled={state => state.servers.managing}
    >
      <ProvisionForm />
    </Modal>
  );
};
