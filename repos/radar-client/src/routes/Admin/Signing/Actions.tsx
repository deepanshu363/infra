import { Button } from 'react-bootstrap';
import { FaCertificate, FaServer } from 'react-icons/fa';
import { MdCategory } from 'react-icons/md';
import { SET_SIGNING_SCREEN } from '../../../redux/slices/signing';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { VscTypeHierarchy } from 'react-icons/vsc';

export const Actions = () => {
  const dispatch = useDispatch();
  const screen = useAppSelector(state => state.signing.screen);
  return (
    <div style={{ whiteSpace: 'nowrap', marginRight: 7 }}>
      <Button
        disabled={screen == 'configs'}
        variant="secondary"
        style={{ borderTopRightRadius: 0, borderBottomRightRadius: 0 }}
        onClick={() => dispatch(SET_SIGNING_SCREEN('configs'))}
      >
        <VscTypeHierarchy /> <span className="hidden-sm">Configs</span>
      </Button>
      <Button
        disabled={screen == 'types'}
        variant="secondary"
        style={{ borderRadius: 0 }}
        onClick={() => dispatch(SET_SIGNING_SCREEN('types'))}
      >
        <MdCategory /> <span className="hidden-sm">Types</span>
      </Button>
      <Button
        disabled={screen == 'certs'}
        variant="secondary"
        style={{ borderRadius: 0 }}
        onClick={() => dispatch(SET_SIGNING_SCREEN('certs'))}
      >
        <FaCertificate /> <span className="hidden-sm">Certs</span>
      </Button>
      <Button
        disabled={screen == 'services'}
        variant="secondary"
        style={{ borderTopLeftRadius: 0, borderBottomLeftRadius: 0 }}
        onClick={() => dispatch(SET_SIGNING_SCREEN('services'))}
      >
        <FaServer /> <span className="hidden-sm">Services</span>
      </Button>
    </div>
  );
};
