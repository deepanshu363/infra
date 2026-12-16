import { ButtonWithLoading } from '../Common/ButtonWithLoading';
import { EXECUTE_SCRIPT } from '../../redux/slices/scripts';
import { Modal } from '../Common/Modal/Modal';
import { Scripts } from '../Admin/Servers/Scripts/Scripts';
import { ShowIf } from '../Utility/Show';
import { useDispatch } from 'react-redux';
import { useAppSelector } from '../../hooks/useSelector';

export const ServerScriptsModal = () => {
  const dispatch = useDispatch();
  const props = useAppSelector(state => state.modals.serverScripts);
  if (!props) {
    return null;
  }
  return (
    <Modal
      disabled={state => state.scripts.executing}
      title="Server scripts"
      margin={0}
      width={720}
      submit={
        <ShowIf
          value={state =>
            Boolean(state.scripts.scriptName) && !state.scripts.results.success.length
          }
        >
          <ButtonWithLoading
            id="ok"
            disabled={state => state.scripts.executing}
            onClick={() => dispatch(EXECUTE_SCRIPT())}
          >
            OK
          </ButtonWithLoading>
        </ShowIf>
      }
    >
      <Scripts />
    </Modal>
  );
};
