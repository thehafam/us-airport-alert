export type EventType =
  | 'GROUND_STOP' | 'GROUND_DELAY' | 'DEPARTURE_DELAY' | 'ARRIVAL_DELAY' | 'CLOSURE';

export interface AirportEvent {
  airport: string;        // IATA/FAA LID (e.g. "SFO")
  type: EventType;
  reason: string;
  avgMin?: number;        // GROUND_DELAY
  minMin?: number;        // ARR/DEP delay
  maxMin?: number;
  trend?: string;         // Increasing | Decreasing | Steady
  endTime?: string;       // GROUND_STOP 예상 종료 (FAA 원문)
  start?: string;         // CLOSURE
  reopen?: string;
  partial?: boolean;      // CLOSURE: 특정 기종/GA만 제한 → 일반 승객 영향 낮음
}

export interface FaaSnapshot {
  updatedAt: string;      // FAA Update_Time 원문
  events: AirportEvent[];
}
