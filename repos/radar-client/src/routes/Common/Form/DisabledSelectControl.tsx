import { Form } from 'react-bootstrap';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithLabel } from './WithLabel';

type DisabledSelectControlProps = {
  name: string;
  selector: (state: RootState) => string;
};

export const DisabledSelectControl = ({ name, selector }: DisabledSelectControlProps) => {
  const value = useAppSelector(selector);
  const id = name.replace(/\s/g, '_').toLowerCase();
  return (
    <WithLabel name={name}>
      <Form.Select id={id} value={value} disabled={true}>
        <option value={value}>{value}</option>
      </Form.Select>
    </WithLabel>
  );
};
