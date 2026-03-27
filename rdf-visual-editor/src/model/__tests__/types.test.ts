import { describe, it, expect } from 'vitest'
import {
  isRequired,
  isMultiValued,
  isLiteral,
  isNestedShape,
  isEnumeration,
  cardinalityLabel,
} from '../types'
import type { HsdProperty } from '../types'
import { XSD } from '../constants'

function makeProperty(overrides: Partial<HsdProperty> = {}): HsdProperty {
  return {
    id: 'urn:test:prop',
    name: 'testProp',
    uri: false,
    ...overrides,
  }
}

describe('isRequired', () => {
  it('returns false when minCount is undefined', () => {
    expect(isRequired(makeProperty())).toBe(false)
  })

  it('returns false when minCount is 0', () => {
    expect(isRequired(makeProperty({ minCount: 0 }))).toBe(false)
  })

  it('returns true when minCount is 1', () => {
    expect(isRequired(makeProperty({ minCount: 1 }))).toBe(true)
  })

  it('returns true when minCount is greater than 1', () => {
    expect(isRequired(makeProperty({ minCount: 3 }))).toBe(true)
  })
})

describe('isMultiValued', () => {
  it('returns true when maxCount is undefined', () => {
    expect(isMultiValued(makeProperty())).toBe(true)
  })

  it('returns true when maxCount is -1 (unbounded)', () => {
    expect(isMultiValued(makeProperty({ maxCount: -1 }))).toBe(true)
  })

  it('returns false when maxCount is 1', () => {
    expect(isMultiValued(makeProperty({ maxCount: 1 }))).toBe(false)
  })

  it('returns true when maxCount is greater than 1', () => {
    expect(isMultiValued(makeProperty({ maxCount: 5 }))).toBe(true)
  })
})

describe('isLiteral', () => {
  it('returns false when no datatype', () => {
    expect(isLiteral(makeProperty())).toBe(false)
  })

  it('returns true when datatype is set', () => {
    expect(isLiteral(makeProperty({ datatype: XSD.STRING }))).toBe(true)
  })
})

describe('isNestedShape', () => {
  it('returns false when no nodeShapeRef', () => {
    expect(isNestedShape(makeProperty())).toBe(false)
  })

  it('returns true when nodeShapeRef is set', () => {
    expect(isNestedShape(makeProperty({ nodeShapeRef: 'urn:shape:Address' }))).toBe(true)
  })
})

describe('isEnumeration', () => {
  it('returns false when no enumerationRef', () => {
    expect(isEnumeration(makeProperty())).toBe(false)
  })

  it('returns true when enumerationRef is set', () => {
    expect(isEnumeration(makeProperty({ enumerationRef: 'urn:enum:Status' }))).toBe(true)
  })
})

describe('cardinalityLabel', () => {
  it('returns "list" for multi-valued property', () => {
    expect(cardinalityLabel(makeProperty({ maxCount: -1 }))).toBe('list')
  })

  it('returns "required" for required single-valued property', () => {
    expect(cardinalityLabel(makeProperty({ minCount: 1, maxCount: 1 }))).toBe('required')
  })

  it('returns "optional" for optional single-valued property', () => {
    expect(cardinalityLabel(makeProperty({ minCount: 0, maxCount: 1 }))).toBe('optional')
  })

  it('returns "list" when maxCount is undefined (default unbounded)', () => {
    expect(cardinalityLabel(makeProperty({ minCount: 1 }))).toBe('list')
  })
})
