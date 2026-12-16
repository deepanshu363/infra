import { Button } from 'react-bootstrap';
import { MdList } from 'react-icons/md';
import { SHOW_SERVER_SCRIPTS_MODAL } from '../../../../redux/slices/modals';
import { useDispatch } from 'react-redux';
import { IfAllowed } from '../../../Auth/IfAllowed';
import { EXECUTE_SCRIPT_API } from '../../../../redux/epics/scripts/executeScriptEpic';

export const Scripts = () => {
  const dispatch = useDispatch();
  return (
    <IfAllowed api={EXECUTE_SCRIPT_API}>
      <Button
        variant="primary"
        style={{ marginRight: 7 }}
        onClick={() => dispatch(SHOW_SERVER_SCRIPTS_MODAL())}
      >
        <MdList /> <span className="hidden-sm">Scripts</span>
      </Button>
    </IfAllowed>
  );
};
