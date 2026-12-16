using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

public partial class JenkinsScriptRecord
{
    [Key]
    public int Id { get; set; }

    public int ServerId { get; set; }

    public int ScriptId { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime Time { get; set; }

    [ForeignKey("ScriptId")]
    [InverseProperty("JenkinsScriptRecords")]
    public virtual JenkinsScript Script { get; set; } = null!;

    [ForeignKey("ServerId")]
    [InverseProperty("JenkinsScriptRecords")]
    public virtual Server Server { get; set; } = null!;
}
