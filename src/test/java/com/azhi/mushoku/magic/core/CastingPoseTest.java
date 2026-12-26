package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CastingPoseTest {
    @Test void clockUsesServerAgeWithoutRewinding() {
        for (int duration : new int[]{100,400}) {
            var c = new ChantClock(duration, duration, 1000);
            assertEquals(0,c.elapsed(999));
            assertEquals(2.25,c.elapsed(1002.25));
            assertSame(c,c.refresh(duration - 20,1020));
            assertSame(c,c.refresh(duration - 20,1021));
            var synced = c.refresh(duration - 40,1038);
            assertEquals(38,synced.elapsed(1038));
            assertEquals(45,synced.elapsed(1043));
            assertEquals(duration,synced.elapsed(1000 + duration));
            assertEquals(duration - 20,new ChantClock(duration,20,90).elapsed(90));
        }
    }

    @Test void easesIntoLiftAndLower() {
        assertEquals(0,CastingPose.lift(0));
        assertTrue(CastingPose.lift(1) < .2);
        assertTrue(CastingPose.lift(4) > .8);
        assertEquals(1,CastingPose.lift(5));
        float start = CastingPose.lift(2);
        assertEquals(start,CastingPose.lower(start,0));
        assertEquals(start/2,CastingPose.lower(start,2.5f));
        assertEquals(0,CastingPose.lower(start,5));
    }

    @Test void fractionalRestartCarriesTheFallingArmWithoutLiftingPastTheTarget() {
        for (double cancel : new double[]{1, 3.9, 4.8, 29, 97.5}) {
            var fall = CastingPose.Handoff.capture(CastingPose.chant(cancel-.001,100,true),
                    CastingPose.chant(cancel,100,true), .001);
            for (double delay : new double[]{.1, 1.54, 3.7, 4.99}) {
                var hand = CastingPose.Handoff.capture(fall.residual(delay-.001),fall.residual(delay),.001);
                double now = 100 + delay;
                var clock = ChantClock.restart(100, now);
                assertEquals(0,clock.elapsed(now));
                assertEquals(100,clock.elapsed(Math.floor(now)+100));
                for (int i=0; i<=500; i++) {
                    double age = clock.elapsed(now+i*.01);
                    var pose = CastingPose.chant(age,100,true).add(hand.residual(age),1);
                    assertTrue(pose.lift() >= 0 && pose.lift() <= 1.00000001);
                    if (i==0) assertEquals(hand.pose(),pose);
                    if (i==500) assertEquals(1,pose.lift());
                }
            }
        }
    }

    @Test void stanceAndEquipmentCannotOverrideTheHoldOrTheLaunch() {
        for (int duration : new int[]{100, 400}) {
            for (double age = 5; age <= duration; age += .25) {
                var pose = CastingPose.chant(age, duration, duration == 100);
                assertEquals(1, pose.lift());
                assertEquals(pose.pitch(-3.1f), pose.pitch(1.5f));
                var standing = CastGeometry.palmOffset(36, pose, -2.4f, false);
                var crouched = CastGeometry.palmOffset(36, pose, .9f, true);
                assertEquals(standing.x(), crouched.x());
                assertEquals(standing.z(), crouched.z());
                assertTrue(standing.y() > crouched.y());
            }
        }
        var water = CastingPose.chant(100, 100, true);
        var storm = CastingPose.chant(400, 400, false);
        assertTrue(storm.pitch(0) < water.pitch(0) - .8);
        assertTrue(storm.leftPitch() < water.leftPitch() - 1);
    }

    @Test void earlyCompletionPacketBlendsFromTheDisplayedFrameRatherThanSnappingToLaunch() {
        for (int duration : new int[]{100, 400}) {
            boolean water = duration == 100;
            var launch = CastingPose.chant(duration, duration, water);
            double age = duration - 2.75;
            var current = CastingPose.chant(age, duration, water);
            var hand = CastingPose.Handoff.capture(CastingPose.chant(age - .001, duration, water), current, .001);
            assertEquals(current, hand.followThrough(0, launch));
            assertEquals(current.coil(), hand.followThrough(.0001, launch).coil(), .0001);
            assertTrue(hand.followThrough(5, launch).lift() > 0);
            assertEquals(CastingPose.Pose.REST, hand.followThrough(10, launch));
            assertEquals(CastingPose.Pose.REST, hand.residual(5));
        }
    }

    @Test void reachesOriginalPalmForBothStancesAndScales() {
        var pose = CastingPose.chant(100,100,true);
        for (double yaw : new double[]{0,45,180,-135}) for (boolean crouch : new boolean[]{true,false}) {
            var old = CastGeometry.palmOffset(yaw,1,0,crouch);
            for (double scale : new double[]{.5,1,2}) {
                var actual = CastGeometry.palmOffset(yaw,pose,-.3f,crouch);
                assertEquals(0,actual.plus(old.times(-1)).times(scale).length(),1e-6);
            }
        }
    }

    @Test void joinsHaveContinuousPositionsAndVelocities() {
        for (double t : new double[]{0,2,5,35,65,95,98,100,398,400}) {
            double dt = .00001;
            boolean water = t<=100;
            int duration = water ? 100 : 400;
            var p = CastingPose.chant(t,duration,water);
            var a = CastingPose.chant(t-dt,duration,water);
            var b = CastingPose.chant(t+dt,duration,water);
            var handoff = CastingPose.Handoff.capture(a,p,dt);
            var fall = handoff.residual(dt);
            var restart = fall.add(CastingPose.chant(dt,duration,water),1);
            assertEquals(p,handoff.residual(0));
            assertEquals(0,handoff.residual(5).lift(),1e-8);
            for (var next : new CastingPose.Pose[]{b,fall,restart}) {
                var jump = a.add(next,1).add(p,-2);
                assertEquals(0,jump.lift()/dt,.0001);
                assertEquals(0,jump.sway()/dt,.0001);
                assertEquals(0,jump.left()/dt,.0001);
                assertEquals(0,jump.reach()/dt,.0001);
                assertEquals(0,jump.coil()/dt,.0001);
                assertEquals(0,jump.sky()/dt,.0001);
                assertEquals(0,(jump.pitch(0))/dt,.0001);
                assertEquals(0,(jump.turn())/dt,.0001);
            }
        }
        for (int fps : new int[]{30,60,120}) for (int t=0; t<=400; t+=2) {
            int frame = t*fps/20;
            assertEquals(CastingPose.chant(t,400,false),CastingPose.chant(frame*20.0/fps,400,false));
        }
    }

    @Test void palmVelocityConvergesThroughLiftLoopsLaunchAndReturn() {
        for (int duration : new int[]{100, 400}) {
            for (double join : new double[]{5, 35, 65, 95, duration}) {
                var middle = CastingPose.chant(join, duration, duration == 100);
                var center = CastGeometry.palmOffset(45, middle, 0, false);
                var release = new CastingPose.Handoff(middle, CastingPose.Pose.REST);
                double previous = Double.POSITIVE_INFINITY;
                for (double dt : new double[]{.1, .01, .001}) {
                    var before = CastingPose.chant(join-dt, duration, duration == 100);
                    var after = join == duration ? release.residual(dt)
                            : CastingPose.chant(join+dt, duration, duration == 100);
                    var incoming = center.plus(CastGeometry.palmOffset(45, before, 0, false).times(-1));
                    var outgoing = CastGeometry.palmOffset(45, after, 0, false).plus(center.times(-1));
                    double error = incoming.plus(outgoing.times(-1)).length()/dt;
                    // Orientation is stored as floats, so sub-pixel errors have a rounding floor.
                    assertTrue(error <= previous + .0002);
                    previous = error;
                }
                assertTrue(previous < .001);
            }
        }
    }
}
