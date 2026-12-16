namespace RadarBackend.Attributes
{
    [AttributeUsage(AttributeTargets.Method)]
    public class AllowEveryone : Attribute
    {
        public AllowEveryone() { }
    }
}
