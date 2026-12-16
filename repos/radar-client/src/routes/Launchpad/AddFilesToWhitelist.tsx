import { VscExclude } from 'react-icons/vsc';
import { Badge, Button } from 'react-bootstrap';
import { SHOW_EDIT_FILES_WHITELIST_MODAL } from '../../redux/slices/modals';
import { useDispatch } from 'react-redux';
import { WithLabel } from '../Common/Form/WithLabel';
import { useAppSelector } from '../../hooks/useSelector';

/**
 * Button that shows the add files to whitelist modal
 */
export const AddWhitelistingExclusions = () => {
  const dispatch = useDispatch();
  const count = useAppSelector(
    state =>
      state.launchpad.component.whitelistingExclusions.map(i => i?.trim()).filter(Boolean).length,
  );

  return (
    <WithLabel>
      <Button
        variant="secondary"
        style={{ display: 'flex', alignItems: 'center', width: '100%' }}
        onClick={() => dispatch(SHOW_EDIT_FILES_WHITELIST_MODAL())}
      >
        <div style={{ overflow: 'hidden', textOverflow: 'ellipsis' }}>
          <VscExclude style={{ marginRight: 5 }} /> Manage whitelisting exclusions
        </div>
        <div style={{ flexGrow: 1 }}></div>
        <Badge>{count}</Badge>
      </Button>
    </WithLabel>
  );
};
