import { arrayEqualByProp, arrayEqualByFunc, arrayEqualByProps } from './comparators';
import { describe, expect, it } from 'vitest';

type Person = {
  Name: string;
  Age: number;
};

const person1 = {
  Name: 'Dave',
  Age: 23,
};
const person2 = {
  Name: 'Dave',
  Age: 34,
};
const person3 = {
  Name: 'Mary',
  Age: 34,
};

describe('comparators', () => {
  describe('arrayEqualByProp', () => {
    it('should compare by name', () => {
      const comparator = arrayEqualByProp<Person>('Name');
      expect(comparator([person1], [person1])).toBe(true);
      expect(comparator([person1], [person2])).toBe(true);
      expect(comparator([person1], [person3])).toBe(false);
      expect(comparator([person2], [person3])).toBe(false);
    });
    it('should compare by age', () => {
      const comparator = arrayEqualByProp<Person>('Age');
      expect(comparator([person1], [person1])).toBe(true);
      expect(comparator([person1], [person2])).toBe(false);
      expect(comparator([person1], [person3])).toBe(false);
      expect(comparator([person2], [person3])).toBe(true);
    });
  });
  describe('arrayEqualByProps', () => {
    it('should compare by name', () => {
      const comparator = arrayEqualByProps<Person>(['Name']);
      expect(comparator([person1], [person1])).toBe(true);
      expect(comparator([person1], [person2])).toBe(true);
      expect(comparator([person1], [person3])).toBe(false);
      expect(comparator([person2], [person3])).toBe(false);
    });
    it('should compare by name and age', () => {
      const comparator = arrayEqualByProps<Person>(['Name', 'Age']);
      expect(comparator([person1], [person1])).toBe(true);
      expect(comparator([person1], [person2])).toBe(false);
      expect(comparator([person1], [person3])).toBe(false);
      expect(comparator([person2], [person3])).toBe(false);
    });
  });
  describe('arrayEqualByFunc', () => {
    it('should compare by name', () => {
      const comparator = arrayEqualByFunc<Person>(person => person.Name);
      expect(comparator([person1], [person1])).toBe(true);
      expect(comparator([person1], [person2])).toBe(true);
      expect(comparator([person1], [person3])).toBe(false);
      expect(comparator([person2], [person3])).toBe(false);
    });
    it('should compare by age', () => {
      const comparator = arrayEqualByFunc<Person>(person => person.Age.toString());
      expect(comparator([person1], [person1])).toBe(true);
      expect(comparator([person1], [person2])).toBe(false);
      expect(comparator([person1], [person3])).toBe(false);
      expect(comparator([person2], [person3])).toBe(true);
    });
    it('should compare by name and age', () => {
      const comparator = arrayEqualByFunc<Person>(person => person.Name + person.Age.toString());
      expect(comparator([person1], [person1])).toBe(true);
      expect(comparator([person1], [person2])).toBe(false);
      expect(comparator([person1], [person3])).toBe(false);
      expect(comparator([person2], [person3])).toBe(false);
    });
  });
});
