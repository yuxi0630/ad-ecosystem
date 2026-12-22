import { useState } from 'react';
import { formatDate } from '../utils.js';

export default function DateField({ value, onChange, type = 'date', ...props }) {
  const [localValue, setLocalValue] = useState('');
  const currentValue = value ?? localValue;
  const includesTime = type === 'datetime-local';
  const [date, time] = currentValue.split('T');

  return (
    <span className="date-field">
      <input
        {...props}
        type={type}
        value={currentValue}
        onChange={event => {
          if (value === undefined) setLocalValue(event.target.value);
          onChange?.(event);
        }}
      />
      <span className="date-field-display" aria-hidden="true">
        {date ? formatDate(date) : '年 / 月 / 日'}{includesTime && (time ? ' ' + time : ' 时:分')}
      </span>
    </span>
  );
}
