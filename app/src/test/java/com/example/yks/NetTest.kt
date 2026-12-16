package com.example.yks
import com.example.yks.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
class NetTest {
    @Test fun net() = assertEquals(28.0, net(30, 8), 1e-9)
    @Test fun lost() = assertEquals(4.5, lostNet(2, 2), 1e-9)
}
