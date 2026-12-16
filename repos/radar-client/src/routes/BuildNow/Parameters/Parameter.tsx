import { BooleanControl } from './BooleanControl';
import { ChoiceControl } from './ChoiceControl';
import { NameProps } from '../../../types/types';
import { StringControl } from './StringControl';
import { useAppSelector } from '../../../hooks/useSelector';

/**
 * Displays a form control for a job parameter
 *
 * @param props The component props
 * @param props.name The name of the parameter to display
 */
export const Parameter = ({ name }: NameProps) => {
  const parameter = useAppSelector(state => state.jobs.parameters.data.find(p => p.name === name)!);
  if (parameter.type === 'BooleanParameterDefinition') {
    return <BooleanControl parameter={parameter} />;
  } else if (parameter.type === 'ChoiceParameterDefinition') {
    return <ChoiceControl parameter={parameter} />;
  } else {
    return <StringControl parameter={parameter} />;
  }
};
