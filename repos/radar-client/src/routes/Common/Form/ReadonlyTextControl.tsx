import { Button, Form, InputGroup } from 'react-bootstrap';
import { ControlHelp, WithLabel } from './WithLabel';
import { CopyToClipboard } from 'react-copy-to-clipboard';
import { MdContentPaste } from 'react-icons/md';
import { TOAST_INFO } from '../../../redux/slices/toast';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

type ReadonlyTextControlProps = {
  name: string;
  help?: ControlHelp;
  selector: (state: RootState) => string;
};

/**
 * A read-only text control, with a button to copy its contents to clipboard
 *
 * @param props The component props
 * @param props.name A name to use as label
 * @param props.help A help message to display on hover
 * @param props.selector Redux state that returns the control value
 */
export const ReadonlyTextControl = ({ name, help, selector }: ReadonlyTextControlProps) => {
  const value = useAppSelector(selector);
  const dispatch = useDispatch();
  const id = name.replace(/\s/g, '_').toLowerCase();
  return (
    <WithLabel name={name} help={help}>
      <InputGroup>
        <Form.Control id={id} value={value} readOnly={true} />
        <CopyToClipboard
          text={value}
          onCopy={() => dispatch(TOAST_INFO({ title: 'Copied to clipboard!' }))}
        >
          <Button aria-label="copy" className="no-outline">
            <MdContentPaste />
          </Button>
        </CopyToClipboard>
      </InputGroup>
    </WithLabel>
  );
};
