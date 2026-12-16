import { Button, FormControl } from 'react-bootstrap';
import { MdDelete, MdAdd } from 'react-icons/md';
import { Message } from '../Common/Message';
import {
  ADD_WHITELIST_EXCLUSION,
  DELETE_WHITELIST_EXCLUSION,
  UPDATE_WHITELIST_EXCLUSION,
} from '../../redux/slices/launchpad';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WithFormData } from '../Product/Triggers/Form/WithFormData';

/**
 * The whitelist form that is displayed in a modal dialog
 */
export const WhitelistForm = () => (
  <WithFormData>
    <GlobForm />
  </WithFormData>
);

function GlobForm() {
  const dispatch = useDispatch();
  var globs = useAppSelector(state => state.launchpad.component.whitelistingExclusions);

  return (
    <form>
      <Message variant="info">
        You may provide a list of file exclusions to apply during the whitelisting operation.
        <br />
        Each entry is a <code>glob</code> and is used to remove any matched files before the
        whitelisting process starts.
      </Message>
      {globs.map((glob, index) => (
        <div
          key={index}
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: '8',
            marginBottom: '10',
          }}
        >
          <FormControl
            value={glob}
            onChange={e =>
              dispatch(UPDATE_WHITELIST_EXCLUSION({ Key: index, Value: e.target.value }))
            }
            placeholder="Enter glob..."
          />
          <Button
            type="button"
            aria-label="remove"
            variant="danger"
            onClick={() => dispatch(DELETE_WHITELIST_EXCLUSION(index))}
            style={{ marginRight: '5px' }}
          >
            <MdDelete />
          </Button>
        </div>
      ))}

      <Button
        variant="primary"
        onClick={() => dispatch(ADD_WHITELIST_EXCLUSION())}
        style={{ width: '100%' }}
      >
        <MdAdd /> Add entry
      </Button>
    </form>
  );
}
