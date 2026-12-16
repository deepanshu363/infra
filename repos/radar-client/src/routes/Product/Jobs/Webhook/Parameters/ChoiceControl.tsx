import { ChoiceParameterProps } from '../../../../Common/Parameters/types';
import { Form } from 'react-bootstrap';
import { UPDATE_PARAMETER } from '../../../../../redux/slices/webhook';
import { useDispatch } from 'react-redux';

export const ChoiceControl = ({ parameter }: ChoiceParameterProps) => {
  const dispatch = useDispatch();
  return (
    <Form.Select
      onChange={e =>
        dispatch(
          UPDATE_PARAMETER({ name: parameter.name, value: (e.target as HTMLSelectElement).value }),
        )
      }
      value={parameter.value}
    >
      {parameter.choices.map(choice => (
        <option key={choice} value={choice}>
          {choice}
        </option>
      ))}
    </Form.Select>
  );
};
