import { Clear } from './Clear';
import { FormGroup, InputGroup } from 'react-bootstrap';
import { Matches } from './Matches';
import { Next } from './Next';
import { Prev } from './Prev';
import { Query } from './Query';

/**
 * Wrapper for the search bar above the console log
 */
export const Search = () => (
  <FormGroup style={{ margin: 15 }}>
    <Matches />
    <InputGroup>
      <Query />
      <Prev />
      <Next />
      <Clear />
    </InputGroup>
  </FormGroup>
);
