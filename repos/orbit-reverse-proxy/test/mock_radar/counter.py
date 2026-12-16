
hits = 0

def reset_radar_hits():
  global hits
  hits = 0

def hit():
  global hits
  hits += 1

def get_radar_hits():
  global hits
  return hits
