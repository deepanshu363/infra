import { FormControl } from 'react-bootstrap';
import { StringParameterProps } from '../../../../Common/Parameters/types';
import { UPDATE_PARAMETER } from '../../../../../redux/slices/webhook';
import { useDispatch } from 'react-redux';

export const StringControl = ({ parameter }: StringParameterProps) => {
  const dispatch = useDispatch();
  return (
    <FormControl
      value={parameter.value}
      onChange={e =>
        dispatch(
          UPDATE_PARAMETER({ name: parameter.name, value: (e.target as HTMLInputElement).value }),
        )
      }
    />
  );
};
