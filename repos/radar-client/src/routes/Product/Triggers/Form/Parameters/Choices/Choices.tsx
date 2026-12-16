import { Join } from '../../../../../Utility/Join';
import { NameProps } from '../../../../../../types/types';
import { selectParameterChoices } from '../../../../../../redux/slices/triggers/helpers';
import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../../../../../hooks/useSelector';

/**
 * Displays the available choices for a parameter
 *
 * @param props The component props
 * @param props.name The name of the target job parameter
 */
export const Choices = ({ name }: NameProps) => {
  const choices = useAppSelector(selectParameterChoices(name), shallowEqual);
  return (
    <Join glue=", " last=" or ">
      {choices.map(choice => (
        <code key={choice}>{choice}</code>
      ))}
    </Join>
  );
};
