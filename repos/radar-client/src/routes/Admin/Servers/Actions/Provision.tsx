import { Button } from 'react-bootstrap';
import { SHOW_PROVISION_SERVERS_MODAL } from '../../../../redux/slices/modals';
import { useDispatch } from 'react-redux';
import { FaRocket } from 'react-icons/fa';
import { IfAllowed } from '../../../Auth/IfAllowed';
import { PROVISION_SERVERS_API } from '../../../../redux/epics/servers/provisionServersEpic';

export const Provision = () => {
  const dispatch = useDispatch();
  return (
    <IfAllowed api={PROVISION_SERVERS_API}>
      <Button
        variant="primary"
        style={{ marginRight: 7 }}
        onClick={() => dispatch(SHOW_PROVISION_SERVERS_MODAL())}
      >
        <FaRocket /> <span className="hidden-sm">Provision</span>
      </Button>
    </IfAllowed>
  );
};
